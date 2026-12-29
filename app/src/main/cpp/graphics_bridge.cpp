#include <jni.h>
#include <android/native_window_jni.h>
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <string>

extern "C" JNIEXPORT jstring JNICALL
Java_com_alphalauncher_app_GraphicsBridge_testSurface(JNIEnv* env, jobject, jobject surface) {
    if (!surface) return env->NewStringUTF("No surface");
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (!window) return env->NewStringUTF("Invalid native window");
    EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    EGLSurface target = EGL_NO_SURFACE;
    EGLContext context = EGL_NO_CONTEXT;
    bool initialized = false;
    std::string report;
    do {
        if (display == EGL_NO_DISPLAY || !eglInitialize(display, nullptr, nullptr)) {
            report = "EGL initialization failed"; break;
        }
        initialized = true;
        if (!eglBindAPI(EGL_OPENGL_ES_API)) { report = "EGL API binding failed"; break; }
        const EGLint attrs[] = {EGL_SURFACE_TYPE, EGL_WINDOW_BIT, EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
            EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_NONE};
        EGLConfig config; EGLint count = 0;
        if (!eglChooseConfig(display, attrs, &config, 1, &count) || count < 1) { report = "No EGL config"; break; }
        EGLint format = 0;
        if (!eglGetConfigAttrib(display, config, EGL_NATIVE_VISUAL_ID, &format) ||
            ANativeWindow_setBuffersGeometry(window, 0, 0, format) != 0) { report = "Window format failed"; break; }
        target = eglCreateWindowSurface(display, config, window, nullptr);
        if (target == EGL_NO_SURFACE) { report = "EGL window surface failed"; break; }
        const EGLint ctxAttrs[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
        context = eglCreateContext(display, config, EGL_NO_CONTEXT, ctxAttrs);
        if (context == EGL_NO_CONTEXT || !eglMakeCurrent(display, target, target, context)) {
            report = "EGL context failed"; break;
        }
        const GLubyte* renderer = glGetString(GL_RENDERER);
        glClearColor(0.20f, 0.04f, 0.40f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);
        if (!eglSwapBuffers(display, target)) { report = "Buffer swap failed"; break; }
        report = "Native EGL frame rendered. GPU: ";
        report += renderer ? reinterpret_cast<const char*>(renderer) : "unknown";
        const GLubyte* version = glGetString(GL_VERSION);
        const GLubyte* vendor = glGetString(GL_VENDOR);
        GLint maxTexture = 0;
        glGetIntegerv(GL_MAX_TEXTURE_SIZE, &maxTexture);
        report += "\nGLES: ";
        report += version ? reinterpret_cast<const char*>(version) : "unknown";
        report += "\nVendor: ";
        report += vendor ? reinterpret_cast<const char*>(vendor) : "unknown";
        report += "\nMax texture size: " + std::to_string(maxTexture);
        report += "\nEGL surface diagnostic only; Minecraft OpenGL compatibility is not established.";
    } while (false);
    if (initialized) {
        eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (context != EGL_NO_CONTEXT) eglDestroyContext(display, context);
        if (target != EGL_NO_SURFACE) eglDestroySurface(display, target);
        eglTerminate(display);
    }
    ANativeWindow_release(window);
    return env->NewStringUTF(report.c_str());
}
