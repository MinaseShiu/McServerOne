#include <jni.h>

#include <dlfcn.h>
#include <cstdio>
#include <cstdlib>
#include <string>
#include <vector>
#include <unistd.h>

using CreateJavaVMFunction = jint (JNICALL *)(JavaVM**, void**, void*);

static int fail(const std::string& message, int code) {
    std::fprintf(stderr, "SERVER_LAUNCH_ERROR|%s\n", message.c_str());
    std::fflush(stderr);
    return code;
}

static bool checkException(JNIEnv* env, const char* stage) {
    if (!env->ExceptionCheck()) return false;
    std::fprintf(stderr, "SERVER_LAUNCH_ERROR|Java exception during %s\n", stage);
    env->ExceptionDescribe();
    env->ExceptionClear();
    return true;
}

int main(int argc, char** argv) {
    if (argc < 4) {
        return fail("参数错误：至少需要 runtime、tmpdir 和 user.home", 2);
    }
    const bool probeOnly = argc == 5 && std::string(argv[4]) == "--probe";
    if (!probeOnly && argc < 6) {
        return fail("参数错误：需要 runtime、tmpdir、user.home、工作目录和服务端 JAR", 2);
    }
    const std::string runtime = argv[1];
    const std::string tempDir = argv[2];
    const std::string userHome = argv[3];
    const std::string workingDirectory = probeOnly ? "" : argv[4];
    const std::string jarPath = probeOnly ? "" : argv[5];
    if (!probeOnly && chdir(workingDirectory.c_str()) != 0) {
        return fail("无法切换到服务器工作目录：" + workingDirectory, 3);
    }
    if (setenv("TMPDIR", tempDir.c_str(), 1) != 0 ||
        setenv("HOME", userHome.c_str(), 1) != 0 ||
        setenv("JAVA_HOME", runtime.c_str(), 1) != 0) {
        return fail("无法设置 JVM 运行环境变量", 4);
    }

    const std::string vmPath = runtime + "/lib/server/libjvm.so";
    void* vmLibrary = dlopen(vmPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (vmLibrary == nullptr) {
        const char* detail = dlerror();
        return fail(std::string("无法加载 libjvm.so：") + (detail ? detail : "未知错误"), 5);
    }
    dlerror();
    auto createJavaVM = reinterpret_cast<CreateJavaVMFunction>(dlsym(vmLibrary, "JNI_CreateJavaVM"));
    const char* symbolError = dlerror();
    if (createJavaVM == nullptr || symbolError != nullptr) {
        return fail(std::string("libjvm.so 缺少 JNI_CreateJavaVM：") + (symbolError ? symbolError : "未知错误"), 6);
    }

    std::vector<std::string> optionStrings = {
        "-Djava.home=" + runtime,
        "-Djava.io.tmpdir=" + tempDir,
        "-Duser.home=" + userHome,
        "-Djava.awt.headless=true",
        "-Djava.class.path=" + jarPath,
        "-Djava.library.path=" + runtime + "/lib",
        "-XX:-UsePerfData",
        "-XX:-UseContainerSupport"
    };
    std::vector<JavaVMOption> options(optionStrings.size());
    for (size_t i = 0; i < optionStrings.size(); ++i) {
        options[i].optionString = const_cast<char*>(optionStrings[i].c_str());
        options[i].extraInfo = nullptr;
    }
    JavaVMInitArgs initArgs{};
    initArgs.version = JNI_VERSION_1_6;
    initArgs.nOptions = static_cast<jint>(options.size());
    initArgs.options = options.data();
    initArgs.ignoreUnrecognized = JNI_FALSE;

    JavaVM* vm = nullptr;
    JNIEnv* env = nullptr;
    const jint vmResult = createJavaVM(&vm, reinterpret_cast<void**>(&env), &initArgs);
    if (vmResult != JNI_OK || vm == nullptr || env == nullptr) {
        return fail("JNI_CreateJavaVM 失败，返回码：" + std::to_string(vmResult), 7);
    }

    if (probeOnly) {
        jstring versionProperty = env->NewStringUTF("java.version");
        jclass systemClass = env->FindClass("java/lang/System");
        jmethodID getProperty = env->GetStaticMethodID(
            systemClass, "getProperty", "(Ljava/lang/String;)Ljava/lang/String;");
        auto versionValue = static_cast<jstring>(
            env->CallStaticObjectMethod(systemClass, getProperty, versionProperty));
        env->DeleteLocalRef(versionProperty);
        if (checkException(env, "reading Java version") || versionValue == nullptr) {
            return fail("无法读取 JVM Java 版本", 8);
        }
        const char* versionChars = env->GetStringUTFChars(versionValue, nullptr);
        const std::string version = versionChars ? versionChars : "unknown";
        if (versionChars) env->ReleaseStringUTFChars(versionValue, versionChars);
        env->DeleteLocalRef(versionValue);
        std::printf("JVM_READY|%s|Android ARM64 HotSpot\n", version.c_str());
        std::fflush(stdout);
        vm->DestroyJavaVM();
        return 0;
    }

    // Read Main-Class from the JAR manifest and invoke it in this HotSpot process.
    jclass jarFileClass = env->FindClass("java/util/jar/JarFile");
    if (jarFileClass == nullptr || checkException(env, "loading JarFile")) return 8;
    jmethodID jarCtor = env->GetMethodID(jarFileClass, "<init>", "(Ljava/lang/String;)V");
    jmethodID getManifest = env->GetMethodID(jarFileClass, "getManifest", "()Ljava/util/jar/Manifest;");
    if (!jarCtor || !getManifest) return fail("无法访问 JAR 清单 API", 9);
    jstring jarName = env->NewStringUTF(jarPath.c_str());
    jobject jarFile = env->NewObject(jarFileClass, jarCtor, jarName);
    env->DeleteLocalRef(jarName);
    if (checkException(env, "opening server JAR") || jarFile == nullptr) return 10;
    jobject manifest = env->CallObjectMethod(jarFile, getManifest);
    if (checkException(env, "reading JAR manifest") || manifest == nullptr) {
        return fail("服务端 JAR 缺少 META-INF/MANIFEST.MF", 11);
    }
    jclass manifestClass = env->FindClass("java/util/jar/Manifest");
    jmethodID getMainAttributes = env->GetMethodID(manifestClass, "getMainAttributes", "()Ljava/util/jar/Attributes;");
    jobject attributes = env->CallObjectMethod(manifest, getMainAttributes);
    jclass attributesClass = env->FindClass("java/util/jar/Attributes");
    jmethodID getValue = env->GetMethodID(attributesClass, "getValue", "(Ljava/lang/String;)Ljava/lang/String;");
    jstring mainClassKey = env->NewStringUTF("Main-Class");
    auto mainClassValue = static_cast<jstring>(env->CallObjectMethod(attributes, getValue, mainClassKey));
    env->DeleteLocalRef(mainClassKey);
    if (checkException(env, "reading Main-Class") || mainClassValue == nullptr) {
        return fail("服务端 JAR 清单中没有 Main-Class", 12);
    }
    const char* mainChars = env->GetStringUTFChars(mainClassValue, nullptr);
    const std::string mainClassName = mainChars ? mainChars : "";
    if (mainChars) env->ReleaseStringUTFChars(mainClassValue, mainChars);
    env->DeleteLocalRef(mainClassValue);
    if (mainClassName.empty()) return fail("服务端 JAR 的 Main-Class 为空", 13);

    jclass classClass = env->FindClass("java/lang/Class");
    jmethodID forName = env->GetStaticMethodID(classClass, "forName", "(Ljava/lang/String;)Ljava/lang/Class;");
    jstring mainName = env->NewStringUTF(mainClassName.c_str());
    jobject mainClass = env->CallStaticObjectMethod(classClass, forName, mainName);
    env->DeleteLocalRef(mainName);
    if (checkException(env, "loading server Main-Class") || mainClass == nullptr) {
        return fail("无法从服务端 JAR 加载主类：" + mainClassName, 14);
    }
    jclass mainClassType = static_cast<jclass>(mainClass);
    jmethodID mainMethod = env->GetStaticMethodID(mainClassType, "main", "([Ljava/lang/String;)V");
    if (mainMethod == nullptr || checkException(env, "resolving server main method")) {
        return fail("服务端主类没有 public static void main(String[])：" + mainClassName, 15);
    }

    const int serverArgc = argc - 6;
    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray serverArgs = env->NewObjectArray(serverArgc, stringClass, nullptr);
    for (int i = 0; i < serverArgc; ++i) {
        jstring value = env->NewStringUTF(argv[i + 6]);
        env->SetObjectArrayElement(serverArgs, i, value);
        env->DeleteLocalRef(value);
    }
    std::printf("SERVER_MAIN|%s\n", mainClassName.c_str());
    std::fflush(stdout);
    env->CallStaticVoidMethod(mainClassType, mainMethod, serverArgs);
    if (checkException(env, "running server main")) return 16;
    return 0;
}
