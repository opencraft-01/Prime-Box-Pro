// native-security.cpp - PrimeBox Pro runtime application self-protection (RASP).
// All checks run from native code so a patched DEX cannot simply return "safe".
#include <jni.h>
#include <cstdio>
#include <cstring>
#include <cstdlib>
#include <cctype>
#include <string>
#include <sys/stat.h>
#include <sys/socket.h>
#include <netinet/in.h>
#include <arpa/inet.h>
#include <sys/time.h>
#include <unistd.h>
#include <sys/system_properties.h>

namespace {

// Production signing certificate SHA-256, XOR-encoded (key 0x5A) so the hex string
// never appears in plain text in the binary.
const unsigned char kCertXor[] = { 56, 104, 63, 63, 106, 108, 62, 106, 111, 59, 60, 111, 104, 60, 59, 106, 98, 104, 109, 110, 109, 106, 99, 105, 106, 98, 56, 110, 106, 98, 108, 56, 109, 62, 111, 106, 57, 104, 59, 109, 59, 110, 59, 62, 99, 108, 106, 106, 56, 105, 104, 62, 105, 104, 105, 99, 57, 62, 98, 59, 109, 107, 111, 56 };
const unsigned char kCertXorKey = 0x5A;

std::string xorDecode(const unsigned char* data, size_t len, unsigned char key) {
    std::string out;
    out.resize(len);
    for (size_t i = 0; i < len; ++i) {
        out[i] = static_cast<char>(data[i] ^ key);
    }
    return out;
}

bool constantTimeEquals(const std::string& a, const std::string& b) {
    if (a.size() != b.size()) return false;
    unsigned char diff = 0;
    for (size_t i = 0; i < a.size(); ++i) {
        diff |= static_cast<unsigned char>(a[i] ^ b[i]);
    }
    return diff == 0;
}

bool fileExists(const char* path) {
    struct stat st;
    return stat(path, &st) == 0;
}

std::string prop(const char* name) {
    char value[PROP_VALUE_MAX + 1];
    int len = __system_property_get(name, value);
    if (len <= 0) return "";
    return std::string(value, static_cast<size_t>(len));
}

bool containsIgnoreCase(const std::string& haystack, const char* needle) {
    if (haystack.empty()) return false;
    std::string lower = haystack;
    for (auto& c : lower) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    std::string n(needle);
    for (auto& c : n) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return lower.find(n) != std::string::npos;
}

bool scanMapsForHook() {
    FILE* f = fopen("/proc/self/maps", "r");
    if (!f) return false;
    char line[512];
    bool found = false;
    while (fgets(line, sizeof(line), f)) {
        if (strstr(line, "frida") || strstr(line, "gum-js-loop") ||
            strstr(line, "gadget") || strstr(line, "linjector") ||
            strstr(line, "substrate") || strstr(line, "xposed")) {
            found = true;
            break;
        }
    }
    fclose(f);
    return found;
}

bool probePort(int port) {
    int sock = socket(AF_INET, SOCK_STREAM, 0);
    if (sock < 0) return false;
    struct timeval tv{};
    tv.tv_sec = 0;
    tv.tv_usec = 200000;
    setsockopt(sock, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));
    setsockopt(sock, SOL_SOCKET, SO_SNDTIMEO, &tv, sizeof(tv));
    struct sockaddr_in addr{};
    addr.sin_family = AF_INET;
    addr.sin_port = htons(static_cast<uint16_t>(port));
    inet_pton(AF_INET, "127.0.0.1", &addr.sin_addr);
    bool open = connect(sock, reinterpret_cast<struct sockaddr*>(&addr), sizeof(addr)) == 0;
    close(sock);
    return open;
}

int tracerPid() {
    FILE* f = fopen("/proc/self/status", "r");
    if (!f) return 0;
    char line[256];
    int pid = 0;
    while (fgets(line, sizeof(line), f)) {
        if (strncmp(line, "TracerPid:", 10) == 0) {
            pid = atoi(line + 10);
            break;
        }
    }
    fclose(f);
    return pid;
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_primebox_app_pro_security_SecurityNative_nativeVerifySignatureHex(
        JNIEnv* env, jobject, jstring hex) {
    if (hex == nullptr) return JNI_FALSE;
    const char* raw = env->GetStringUTFChars(hex, nullptr);
    std::string provided = raw ? raw : "";
    if (raw) env->ReleaseStringUTFChars(hex, raw);
    for (auto& c : provided) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    std::string expected = xorDecode(kCertXor, sizeof(kCertXor), kCertXorKey);
    return constantTimeEquals(provided, expected) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_primebox_app_pro_security_SecurityNative_nativeDetectFrida(JNIEnv*, jobject) {
    if (scanMapsForHook()) return JNI_TRUE;
    if (probePort(27042) || probePort(27043)) return JNI_TRUE;
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_primebox_app_pro_security_SecurityNative_nativeDetectDebugger(JNIEnv*, jobject) {
    if (tracerPid() > 0) return JNI_TRUE;
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_primebox_app_pro_security_SecurityNative_nativeDetectRoot(JNIEnv*, jobject) {
    static const char* kPaths[] = {
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
            "/system/app/Superuser.apk", "/system/xbin/busybox",
            "/data/adb/magisk", "/data/adb/modules"
    };
    for (const char* path : kPaths) {
        if (fileExists(path)) return JNI_TRUE;
    }
    if (prop("ro.debuggable") == "1") return JNI_TRUE;
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_primebox_app_pro_security_SecurityNative_nativeDetectEmulator(JNIEnv*, jobject) {
    if (prop("ro.kernel.qemu") == "1") return JNI_TRUE;
    std::string hardware = prop("ro.hardware");
    if (containsIgnoreCase(hardware, "goldfish") || containsIgnoreCase(hardware, "ranchu") ||
        containsIgnoreCase(hardware, "qemu")) {
        return JNI_TRUE;
    }
    std::string fingerprint = prop("ro.build.fingerprint");
    if (containsIgnoreCase(fingerprint, "generic") || containsIgnoreCase(fingerprint, "vbox86") ||
        containsIgnoreCase(fingerprint, "emulator")) {
        return JNI_TRUE;
    }
    std::string model = prop("ro.product.model");
    if (containsIgnoreCase(model, "sdk") || containsIgnoreCase(model, "emulator") ||
        containsIgnoreCase(model, "android sdk built for")) {
        return JNI_TRUE;
    }
    return JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_primebox_app_pro_security_SecurityNative_nativeGetSecret(JNIEnv* env, jobject, jint id) {
    // XOR-encoded app secrets, decrypted in memory only when requested.
    static const unsigned char kSalt[] = { 0x2a, 0x28, 0x33, 0x37, 0x3f, 0x38, 0x35, 0x22, 0x77, 0x33, 0x34, 0x2e, 0x3f, 0x3d, 0x28, 0x33, 0x2e, 0x23, 0x77, 0x29, 0x3b, 0x36, 0x2e };
    switch (id) {
        case 0: {
            std::string out = xorDecode(kSalt, sizeof(kSalt), 0x5A);
            return env->NewStringUTF(out.c_str());
        }
        default:
            return env->NewStringUTF("");
    }
}

}  // extern "C"
