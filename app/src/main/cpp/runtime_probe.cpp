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

extern "C" JNIEXPORT jstring JNICALL
Java_com_alphalauncher_app_NativeRuntimeProbe_launchMain(JNIEnv* env, jobject, jstring path, jstring classpath, jstring mainClass, jobjectArray arguments) {
    if (!path || !classpath || !mainClass || !arguments) return env->NewStringUTF("Missing launch arguments");
    auto read = [env](jstring value) -> std::string {
        const char* chars = env->GetStringUTFChars(value, nullptr);
        if (!chars) return {};
        std::string result(chars);
        env->ReleaseStringUTFChars(value, chars);
        return result;
    };
    std::string dir = read(path), cp = read(classpath), main = read(mainClass);
    if (env->ExceptionCheck()) return nullptr;
    if (dir.empty() || cp.empty() || main.empty()) return env->NewStringUTF("Empty launch arguments");
    std::vector<std::string> values;
    for (jsize i = 0; i < env->GetArrayLength(arguments); ++i) {
        auto value = static_cast<jstring>(env->GetObjectArrayElement(arguments, i));
        if (!value) return env->NewStringUTF("Null game argument");
        values.push_back(read(value));
        env->DeleteLocalRef(value);
        if (env->ExceptionCheck()) return nullptr;
    }
    void* handle = dlopen((dir + "/lib/libjvm.so").c_str(), RTLD_NOW | RTLD_LOCAL);
    if (!handle) return env->NewStringUTF("Unable to load JVM library");
    using CreateVM = jint (*)(JavaVM**, void**, void*);
    auto create = reinterpret_cast<CreateVM>(dlsym(handle, "JNI_CreateJavaVM"));
    if (!create) return env->NewStringUTF("JNI_CreateJavaVM missing");
    std::string home = "-Djava.home=" + dir, classPath = "-Djava.class.path=" + cp;
    std::string nativePath = "-Djava.library.path=" + dir.substr(0, dir.find_last_of('/')) + "/../game/natives/1.16.5";
    JavaVMOption options[3]{};
    options[0].optionString = const_cast<char*>(home.c_str());
    options[1].optionString = const_cast<char*>(classPath.c_str());
    options[2].optionString = const_cast<char*>(nativePath.c_str());
    JavaVMInitArgs init{};
    init.version = JNI_VERSION_1_6;
    init.nOptions = 3;
    init.options = options;
    init.ignoreUnrecognized = JNI_FALSE;
    JavaVM* vm = nullptr;
    JNIEnv* gameEnv = nullptr;
    jint result = create(&vm, reinterpret_cast<void**>(&gameEnv), &init);
    if (result != JNI_OK || !gameEnv) return env->NewStringUTF(("JVM creation failed: " + std::to_string(result)).c_str());
    for (char& c : main) if (c == '.') c = '/';
    jclass cls = gameEnv->FindClass(main.c_str());
    if (!cls) { gameEnv->ExceptionDescribe(); gameEnv->ExceptionClear(); return env->NewStringUTF("Game main class not found"); }
    jmethodID method = gameEnv->GetStaticMethodID(cls, "main", "([Ljava/lang/String;)V");
    if (!method) { gameEnv->ExceptionDescribe(); gameEnv->ExceptionClear(); return env->NewStringUTF("Game main method not found"); }
    jclass stringClass = gameEnv->FindClass("java/lang/String");
    if (!stringClass) { gameEnv->ExceptionDescribe(); gameEnv->ExceptionClear(); return env->NewStringUTF("String class unavailable"); }
    jobjectArray args = gameEnv->NewObjectArray(static_cast<jsize>(values.size()), stringClass, nullptr);
    if (!args) { gameEnv->ExceptionDescribe(); gameEnv->ExceptionClear(); return env->NewStringUTF("Argument allocation failed"); }
    for (size_t i = 0; i < values.size(); ++i) {
        jstring value = gameEnv->NewStringUTF(values[i].c_str());
        if (!value) { gameEnv->ExceptionDescribe(); gameEnv->ExceptionClear(); return env->NewStringUTF("Argument conversion failed"); }
        gameEnv->SetObjectArrayElement(args, static_cast<jsize>(i), value);
        gameEnv->DeleteLocalRef(value);
        if (gameEnv->ExceptionCheck()) { gameEnv->ExceptionDescribe(); gameEnv->ExceptionClear(); return env->NewStringUTF("Argument setup failed"); }
    }
    gameEnv->CallStaticVoidMethod(cls, method, args);
    if (gameEnv->ExceptionCheck()) {
        jthrowable error = gameEnv->ExceptionOccurred();
        gameEnv->ExceptionDescribe();
        gameEnv->ExceptionClear();
        std::string message = "Game main threw an exception; see logcat";
        jclass throwable = gameEnv->FindClass("java/lang/Throwable");
        if (throwable) {
            jmethodID toString = gameEnv->GetMethodID(throwable, "toString", "()Ljava/lang/String;");
            if (toString && error) {
                auto detail = static_cast<jstring>(gameEnv->CallObjectMethod(error, toString));
                if (!gameEnv->ExceptionCheck() && detail) {
                    const char* chars = gameEnv->GetStringUTFChars(detail, nullptr);
                    if (chars) { message = std::string("Game main exception: ") + chars; gameEnv->ReleaseStringUTFChars(detail, chars); }
                }
            }
        }
        if (gameEnv->ExceptionCheck()) gameEnv->ExceptionClear();
        return env->NewStringUTF(message.c_str());
    }
    return env->NewStringUTF("Game main returned");
}
