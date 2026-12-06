#include <jni.h>

#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "cactus.h"

#ifdef __ANDROID__
#include <android/log.h>
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "VoiceJournal", __VA_ARGS__)
#else
#define LOGE(...) ((void)0)
#endif

namespace {

constexpr size_t kMinTranscribeBuffer = 256 * 1024;
constexpr size_t kBytesPerAudioSecond = 4096;
constexpr jsize kMaxSamples = 16000 * 600;

std::mutex g_mutex;
std::string g_last_error;
unsigned char* g_model = nullptr;
size_t g_model_size = 0;
bool g_loaded = false;

void set_error(const std::string& message) {
    g_last_error = message;
    LOGE("%s", message.c_str());
}

std::string engine_error(int rc, const char* out_buffer) {
    const char* last = cactus_last_error();
    std::string text = (last && *last) ? last : "";
    const std::string detail = (out_buffer && *out_buffer) ? out_buffer : "";
    if (!detail.empty() && detail != text) text = text.empty() ? detail : text + "; " + detail;
    if (text.empty()) text = "the engine failed";
    return text + " (code " + std::to_string(rc) + ")";
}

std::string to_utf8(JNIEnv* env, jstring s) {
    if (!s) return std::string();
    const char* chars = env->GetStringUTFChars(s, nullptr);
    if (!chars) return std::string();
    std::string out(chars);
    env->ReleaseStringUTFChars(s, chars);
    return out;
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL
Java_com_myvoicejournal_app_CactusEngine_nativeLoadModel(JNIEnv* env, jclass, jstring jpath) {
    const std::string path = to_utf8(env, jpath);
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_loaded) return 0;
    if (path.empty()) {
        set_error("no model path was given");
        return -1;
    }
    const int fd = open(path.c_str(), O_RDONLY);
    if (fd < 0) {
        set_error("cannot open model file: " + path);
        return -1;
    }
    struct stat st{};
    if (fstat(fd, &st) != 0 || st.st_size <= 0) {
        close(fd);
        set_error("cannot stat model file: " + path);
        return -1;
    }
    void* mapped = mmap(nullptr, static_cast<size_t>(st.st_size), PROT_READ, MAP_PRIVATE, fd, 0);
    close(fd);
    if (mapped == MAP_FAILED) {
        set_error("cannot map model file: " + path);
        return -1;
    }
    const int rc = cactus_load(static_cast<const unsigned char*>(mapped),
                               static_cast<unsigned long long>(st.st_size));
    if (rc < 0) {
        munmap(mapped, static_cast<size_t>(st.st_size));
        set_error("cactus_load failed: " + engine_error(rc, nullptr));
        return -1;
    }
    g_model = static_cast<unsigned char*>(mapped);
    g_model_size = static_cast<size_t>(st.st_size);
    g_loaded = true;
    g_last_error.clear();
    return 0;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_myvoicejournal_app_CactusEngine_nativeModels(JNIEnv*, jclass) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_loaded) return 0;
    return cactus_models();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_myvoicejournal_app_CactusEngine_nativeLastError(JNIEnv* env, jclass) {
    std::lock_guard<std::mutex> lock(g_mutex);
    return env->NewStringUTF(g_last_error.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_myvoicejournal_app_CactusEngine_nativeTranscribe(JNIEnv* env, jclass,
                                                          jfloatArray jsamples,
                                                          jstring jlanguage,
                                                          jstring jkeywords) {
    if (!jsamples) {
        std::lock_guard<std::mutex> lock(g_mutex);
        set_error("no audio was given");
        return nullptr;
    }
    const jsize n = env->GetArrayLength(jsamples);
    if (n <= 0 || n > kMaxSamples) {
        std::lock_guard<std::mutex> lock(g_mutex);
        set_error(n <= 0 ? "the recording is empty" : "the recording is too long");
        return nullptr;
    }
    const std::string language = to_utf8(env, jlanguage);
    const std::string keywords = to_utf8(env, jkeywords);
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_loaded) {
        set_error("the model is not loaded");
        return nullptr;
    }
    try {
        std::vector<float> samples(static_cast<size_t>(n));
        env->GetFloatArrayRegion(jsamples, 0, n, samples.data());
        const size_t seconds = static_cast<size_t>(n) / 16000 + 1;
        const size_t capacity = kMinTranscribeBuffer + seconds * kBytesPerAudioSecond;
        std::vector<char> out(capacity, 0);
        const int rc = cactus_transcribe(samples.data(), n,
                                         language.empty() ? nullptr : language.c_str(),
                                         keywords.empty() ? nullptr : keywords.c_str(),
                                         0, out.data(), static_cast<int>(out.size() - 1));
        if (rc < 0) {
            set_error("cactus_transcribe failed: " + engine_error(rc, out.data()));
            return nullptr;
        }
        g_last_error.clear();
        return env->NewStringUTF(out.data());
    } catch (const std::bad_alloc&) {
        set_error("out of memory");
        return nullptr;
    }
}
