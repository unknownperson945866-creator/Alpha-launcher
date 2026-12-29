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

#include <vector>

extern "C" JNIEXPORT jstring JNICALL
Java_com_alphalauncher_app_NativeRuntimeProbe_startJvm(JNIEnv* env, jobject, jstring path) {
    if (!path) return env->NewStringUTF("Missing runtime path");
    const char* raw = env->GetStringUTFChars(path, nullptr);
    if (!raw) return nullptr;
    std::string dir(raw);
    env->ReleaseStringUTFChars(path, raw);
    static bool attempted = false;
    if (attempted) return env->NewStringUTF("JVM startup already attempted; restart the diagnostic process.");
    attempted = true;
    void* handle = dlopen((dir + "/lib/libjvm.so").c_str(), RTLD_NOW | RTLD_LOCAL);
    if (!handle) {
        const char* e = dlerror();
        std::string msg = std::string("JVM library load failed: ") + (e ? e : "unknown");
        return env->NewStringUTF(msg.c_str());
    }
    using CreateVM = jint (*)(JavaVM**, void**, void*);
    auto create = reinterpret_cast<CreateVM>(dlsym(handle, "JNI_CreateJavaVM"));
    if (!create) return env->NewStringUTF("JNI_CreateJavaVM not found");
    std::string home = "-Djava.home=" + dir;
    JavaVMOption option{};
    option.optionString = const_cast<char*>(home.c_str());
    JavaVMInitArgs args{};
    args.version = JNI_VERSION_1_6;
    args.nOptions = 1;
    args.options = &option;
    args.ignoreUnrecognized = JNI_FALSE;
    JavaVM* vm = nullptr;
    JNIEnv* vmEnv = nullptr;
    jint result = create(&vm, reinterpret_cast<void**>(&vmEnv), &args);
    if (result != JNI_OK || !vmEnv)
        return env->NewStringUTF(("JNI_CreateJavaVM failed, code " + std::to_string(result)).c_str());
    std::string report = "JVM created successfully.\n";
    jclass system = vmEnv->FindClass("java/lang/System");
    if (system) {
        jmethodID get = vmEnv->GetStaticMethodID(system, "getProperty", "(Ljava/lang/String;)Ljava/lang/String;");
        if (get) {
            for (const char* property : {"java.version", "java.home", "os.arch", "os.name"}) {
                jstring key = vmEnv->NewStringUTF(property);
                if (!key || vmEnv->ExceptionCheck()) {
                    vmEnv->ExceptionClear();
                    report += std::string(property) + ": unavailable\n";
                    continue;
                }
                auto value = static_cast<jstring>(vmEnv->CallStaticObjectMethod(system, get, key));
                if (vmEnv->ExceptionCheck()) {
                    vmEnv->ExceptionClear();
                    report += std::string(property) + ": unavailable\n";
                } else if (value) {
                    const char* chars = vmEnv->GetStringUTFChars(value, nullptr);
                    if (chars) {
                        report += std::string(property) + ": " + chars + "\n";
                        vmEnv->ReleaseStringUTFChars(value, chars);
                    } else {
                        if (vmEnv->ExceptionCheck()) vmEnv->ExceptionClear();
                        report += std::string(property) + ": unavailable\n";
                    }
                    vmEnv->DeleteLocalRef(value);
                } else {
                    report += std::string(property) + ": unavailable\n";
                }
                vmEnv->DeleteLocalRef(key);
            }
        }
    }
    if (vmEnv->ExceptionCheck()) { vmEnv->ExceptionClear(); report += "Java property check failed.\n"; }
    report += "Diagnostic only; Minecraft has not been launched.";
    // Do not destroy the VM here: shutdown may block. The diagnostic process is disposable.
    return env->NewStringUTF(report.c_str());
}
