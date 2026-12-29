#include <jni.h>
#include <dlfcn.h>
#include <string>

extern "C" JNIEXPORT jstring JNICALL
Java_com_alphalauncher_app_NativeRuntimeProbe_probe(JNIEnv* env, jobject, jstring path) {
    if (!path) return env->NewStringUTF("Missing runtime path");
    const char* raw = env->GetStringUTFChars(path, nullptr);
    if (!raw) return nullptr;
    std::string dir(raw);
    env->ReleaseStringUTFChars(path, raw);
    std::string report;
    for (const char* name : {"libjli.so", "libjvm.so"}) {
        std::string file = dir + "/lib/" + name;
        dlerror();
        void* handle = dlopen(file.c_str(), RTLD_NOW | RTLD_LOCAL);
        if (!handle) {
            const char* error = dlerror();
            report += std::string(name) + ": load failed: " + (error ? error : "unknown") + "\n";
            continue;
        }
        const char* symbol = std::string(name) == "libjli.so" ? "JLI_Launch" : "JNI_CreateJavaVM";
        dlerror();
        void* entry = dlsym(handle, symbol);
        report += std::string(name) + (entry ? ": loaded; entry point present\n" : ": loaded; entry point missing\n");
        // Keep the library mapped until this diagnostic process exits.
    }
    report += "No JVM was started. Android linker restrictions may prevent loading imported libraries.";
    return env->NewStringUTF(report.c_str());
}
