cmake_minimum_required(VERSION 3.22.1)
project(mcserverone_jvm_launcher LANGUAGES C CXX)

# This is a standalone PIE executable, not an Android JNI library. It is
# packaged in nativeLibraryDir and started as a child process so HotSpot does
# not attempt to create a second JavaVM inside the app's existing ART process.
add_executable(jvm_launcher jvm_launcher.cpp)
set_target_properties(jvm_launcher PROPERTIES
    OUTPUT_NAME "libjvm_launcher.so"
    SUFFIX ""
)
target_compile_features(jvm_launcher PRIVATE cxx_std_17)
target_link_libraries(jvm_launcher PRIVATE dl log)

set(PACKAGED_LAUNCHER_DIR
    "${CMAKE_CURRENT_SOURCE_DIR}/../../../build/generated/jvmLauncherJniLibs/${ANDROID_ABI}"
)
add_custom_command(TARGET jvm_launcher POST_BUILD
    COMMAND ${CMAKE_COMMAND} -E make_directory "${PACKAGED_LAUNCHER_DIR}"
    COMMAND ${CMAKE_COMMAND} -E copy_if_different
        "$<TARGET_FILE:jvm_launcher>"
        "${PACKAGED_LAUNCHER_DIR}/libjvm_launcher.so"
    COMMENT "Packaging standalone HotSpot launcher for ${ANDROID_ABI}"
)
