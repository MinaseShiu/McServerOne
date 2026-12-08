#include <jni.h>

#include <dlfcn.h>
#include <cstdio>
#include <cstdlib>
#include <string>
#include <vector>

using CreateJavaVMFunction = jint (JNICALL *)(JavaVM**, void**, void*);

static int fail(const std::string& message, int code) {
    std::fprintf(stderr, "JVM_ERROR|%s\n", message.c_str());
    std::fflush(stderr);
    return code;
}

int main(int argc, char** argv) {
    if (argc != 4) {
        return fail("参数错误：需要 runtime、tmpdir 和 user.home 路径", 2);
    }

    const std::string runtime = argv[1];
    const std::string tempDir = argv[2];
    const std::string userHome = argv[3];
    const std::string vmPath = runtime + "/lib/server/libjvm.so";
    const std::string libraryPath = runtime + "/lib/server:" + runtime + "/lib";

    if (setenv("TMPDIR", tempDir.c_str(), 1) != 0 ||
        setenv("HOME", userHome.c_str(), 1) != 0 ||
        setenv("JAVA_HOME", runtime.c_str(), 1) != 0 ||
        setenv("LD_LIBRARY_PATH", libraryPath.c_str(), 1) != 0) {
        return fail("无法设置 JVM 运行环境变量", 3);
    }

    void* vmLibrary = dlopen(vmPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (vmLibrary == nullptr) {
        const char* detail = dlerror();
        return fail(std::string("无法加载 libjvm.so：") +
                    (detail == nullptr ? "未知动态链接器错误" : detail), 4);
    }

    dlerror();
    auto createJavaVM = reinterpret_cast<CreateJavaVMFunction>(
        dlsym(vmLibrary, "JNI_CreateJavaVM"));
    const char* symbolError = dlerror();
    if (createJavaVM == nullptr || symbolError != nullptr) {
        return fail(std::string("libjvm.so 缺少 JNI_CreateJavaVM：") +
                    (symbolError == nullptr ? "未知符号错误" : symbolError), 5);
    }

    std::vector<std::string> optionStrings = {
        "-Djava.home=" + runtime,
        "-Djava.io.tmpdir=" + tempDir,
        "-Duser.home=" + userHome,
        "-Djava.awt.headless=true",
        "-Djava.library.path=" + runtime + "/lib",
        "-XX:-UsePerfData",
        "-XX:-UseContainerSupport"
    };
    std::vector<JavaVMOption> options(optionStrings.size());
    for (size_t index = 0; index < optionStrings.size(); ++index) {
        options[index].optionString = const_cast<char*>(optionStrings[index].c_str());
        options[index].extraInfo = nullptr;
    }

    JavaVMInitArgs arguments{};
    arguments.version = JNI_VERSION_1_8;
    arguments.nOptions = static_cast<jint>(options.size());
    arguments.options = options.data();
    arguments.ignoreUnrecognized = JNI_FALSE;

    JavaVM* vm = nullptr;
    JNIEnv* env = nullptr;
    const jint result = createJavaVM(&vm, reinterpret_cast<void**>(&env), &arguments);
    if (result != JNI_OK || vm == nullptr || env == nullptr) {
        return fail("JNI_CreateJavaVM 失败，返回码：" + std::to_string(result), 6);
    }

    jclass systemClass = env->FindClass("java/lang/System");
    if (systemClass == nullptr) {
        return fail("HotSpot 已创建，但无法访问 java.lang.System", 7);
    }

    jmethodID getProperty = env->GetStaticMethodID(
        systemClass, "getProperty",
        "(Ljava/lang/String;)Ljava/lang/String;");
    if (getProperty == nullptr) {
        return fail("HotSpot 已创建，但无法读取系统属性", 8);
    }

    auto readProperty = [&](const char* key) -> std::string {
        jstring keyString = env->NewStringUTF(key);
        auto value = static_cast<jstring>(
            env->CallStaticObjectMethod(systemClass, getProperty, keyString));
        env->DeleteLocalRef(keyString);
        if (env->ExceptionCheck() || value == nullptr) {
            env->ExceptionDescribe();
            env->ExceptionClear();
            return "unknown";
        }
        const char* chars = env->GetStringUTFChars(value, nullptr);
        std::string resultValue = chars == nullptr ? "unknown" : chars;
        if (chars != nullptr) env->ReleaseStringUTFChars(value, chars);
        env->DeleteLocalRef(value);
        return resultValue;
    };

    const std::string version = readProperty("java.version");
    const std::string vmName = readProperty("java.vm.name");
    std::printf("JVM_READY|%s|%s\n", version.c_str(), vmName.c_str());
    std::fflush(stdout);

    // The probe is an isolated child process. Let the OS reclaim the VM and
    // its native threads on exit; do not try to tear down HotSpot in-process.
    return 0;
}
