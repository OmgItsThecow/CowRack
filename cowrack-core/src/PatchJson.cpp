#include "cowrack/PatchJson.h"

#include <cctype>
#include <cstdlib>
#include <map>
#include <string>
#include <variant>
#include <vector>

namespace cowrack {
namespace {

struct JsonValue {
    using Array = std::vector<JsonValue>;
    using Object = std::map<std::string, JsonValue>;
    std::variant<std::nullptr_t, bool, double, std::string, Array, Object> data = nullptr;

    bool isObject() const { return std::holds_alternative<Object>(data); }
    bool isArray() const { return std::holds_alternative<Array>(data); }
    bool isString() const { return std::holds_alternative<std::string>(data); }
    bool isNumber() const { return std::holds_alternative<double>(data); }

    const Object& asObject() const { return std::get<Object>(data); }
    const Array& asArray() const { return std::get<Array>(data); }
    const std::string& asString() const { return std::get<std::string>(data); }
    double asNumber() const { return std::get<double>(data); }

    const JsonValue* find(const std::string& key) const {
        if (!isObject()) return nullptr;
        const auto& obj = asObject();
        const auto it = obj.find(key);
        return (it != obj.end()) ? &it->second : nullptr;
    }
};

class JsonParser {
public:
    explicit JsonParser(std::string_view src) : src_(src) {}

    bool parse(JsonValue& out, std::string& err) {
        skipWs();
        if (!parseValue(out, err)) return false;
        skipWs();
        return true;
    }

private:
    void skipWs() {
        while (pos_ < src_.size() && std::isspace(static_cast<unsigned char>(src_[pos_]))) {
            ++pos_;
        }
    }

    char peek() const { return pos_ < src_.size() ? src_[pos_] : '\0'; }
    char get() { return pos_ < src_.size() ? src_[pos_++] : '\0'; }

    bool parseValue(JsonValue& out, std::string& err) {
        skipWs();
        const char c = peek();
        if (c == '{') return parseObject(out, err);
        if (c == '[') return parseArray(out, err);
        if (c == '"') {
            std::string s;
            if (!parseString(s, err)) return false;
            out.data = std::move(s);
            return true;
        }
        if (c == 't' && src_.substr(pos_, 4) == "true") {
            pos_ += 4;
            out.data = true;
            return true;
        }
        if (c == 'f' && src_.substr(pos_, 5) == "false") {
            pos_ += 5;
            out.data = false;
            return true;
        }
        if (c == 'n' && src_.substr(pos_, 4) == "null") {
            pos_ += 4;
            out.data = nullptr;
            return true;
        }
        if (c == '-' || std::isdigit(static_cast<unsigned char>(c))) {
            return parseNumber(out, err);
        }
        err = "Unexpected character in JSON";
        return false;
    }

    bool parseString(std::string& out, std::string& err) {
        if (get() != '"') {
            err = "Expected '\"'";
            return false;
        }
        out.clear();
        while (pos_ < src_.size()) {
            const char c = get();
            if (c == '"') return true;
            if (c == '\\') {
                if (pos_ >= src_.size()) {
                    err = "Unterminated escape";
                    return false;
                }
                const char esc = get();
                switch (esc) {
                    case '"': out.push_back('"'); break;
                    case '\\': out.push_back('\\'); break;
                    case '/': out.push_back('/'); break;
                    case 'n': out.push_back('\n'); break;
                    case 'r': out.push_back('\r'); break;
                    case 't': out.push_back('\t'); break;
                    default: out.push_back(esc); break;
                }
            } else {
                out.push_back(c);
            }
        }
        err = "Unterminated string";
        return false;
    }

    bool parseNumber(JsonValue& out, std::string& err) {
        const size_t start = pos_;
        if (peek() == '-') ++pos_;
        while (pos_ < src_.size() && std::isdigit(static_cast<unsigned char>(src_[pos_]))) ++pos_;
        if (peek() == '.') {
            ++pos_;
            while (pos_ < src_.size() && std::isdigit(static_cast<unsigned char>(src_[pos_]))) ++pos_;
        }
        if (peek() == 'e' || peek() == 'E') {
            ++pos_;
            if (peek() == '+' || peek() == '-') ++pos_;
            while (pos_ < src_.size() && std::isdigit(static_cast<unsigned char>(src_[pos_]))) ++pos_;
        }
        const std::string numStr(src_.substr(start, pos_ - start));
        char* endPtr = nullptr;
        const double val = std::strtod(numStr.c_str(), &endPtr);
        if (endPtr == numStr.c_str()) {
            err = "Invalid number";
            return false;
        }
        out.data = val;
        return true;
    }

    bool parseArray(JsonValue& out, std::string& err) {
        get(); // '['
        JsonValue::Array arr;
        skipWs();
        if (peek() == ']') {
            get();
            out.data = std::move(arr);
            return true;
        }
        while (true) {
            JsonValue elem;
            if (!parseValue(elem, err)) return false;
            arr.push_back(std::move(elem));
            skipWs();
            if (peek() == ',') {
                get();
                continue;
            }
            if (peek() == ']') {
                get();
                out.data = std::move(arr);
                return true;
            }
            err = "Expected ',' or ']' in array";
            return false;
        }
    }

    bool parseObject(JsonValue& out, std::string& err) {
        get(); // '{'
        JsonValue::Object obj;
        skipWs();
        if (peek() == '}') {
            get();
            out.data = std::move(obj);
            return true;
        }
        while (true) {
            skipWs();
            std::string key;
            if (!parseString(key, err)) return false;
            skipWs();
            if (get() != ':') {
                err = "Expected ':' in object";
                return false;
            }
            JsonValue val;
            if (!parseValue(val, err)) return false;
            obj[std::move(key)] = std::move(val);
            skipWs();
            if (peek() == ',') {
                get();
                continue;
            }
            if (peek() == '}') {
                get();
                out.data = std::move(obj);
                return true;
            }
            err = "Expected ',' or '}' in object";
            return false;
        }
    }

    std::string_view src_;
    size_t pos_ = 0;
};

} // namespace

PatchLoadResult loadPatchFromJson(std::string_view json, RackGraph& graph) {
    PatchLoadResult res;
    JsonValue root;
    JsonParser parser(json);
    if (!parser.parse(root, res.error)) {
        return res;
    }
    if (!root.isObject()) {
        res.error = "Root JSON value must be an object";
        return res;
    }

    graph.clear();

    if (const auto* name = root.find("name"); name && name->isString()) {
        res.patchName = name->asString();
    }
    if (const auto* bpm = root.find("bpm"); bpm && bpm->isNumber()) {
        res.bpm = static_cast<float>(bpm->asNumber());
    }

    if (const auto* modules = root.find("modules"); modules && modules->isArray()) {
        for (const auto& m : modules->asArray()) {
            if (!m.isObject()) continue;
            const auto* idVal = m.find("id");
            const auto* typeVal = m.find("type");
            if (!idVal || !idVal->isString() || !typeVal || !typeVal->isString()) {
                res.error = "Module entry missing string 'id' or 'type'";
                return res;
            }
            ModuleType type = ModuleType::OUT;
            if (!parseModuleType(typeVal->asString(), type)) {
                res.error = "Unknown module type: " + typeVal->asString();
                return res;
            }
            const int modIdx = graph.addModule(idVal->asString(), type);
            if (const auto* params = m.find("params"); params && params->isObject()) {
                for (const auto& [k, v] : params->asObject()) {
                    if (v.isNumber()) {
                        const int pIdx = std::atoi(k.c_str());
                        graph.setModuleParam(modIdx, pIdx, static_cast<float>(v.asNumber()));
                    }
                }
            }
        }
    }

    if (const auto* cables = root.find("cables"); cables && cables->isArray()) {
        for (const auto& c : cables->asArray()) {
            if (!c.isObject()) continue;
            const auto* fromVal = c.find("from");
            const auto* toVal = c.find("to");
            const auto* fromPort = c.find("fromPort");
            const auto* toPort = c.find("toPort");
            if (!fromVal || !fromVal->isString() || !toVal || !toVal->isString()) continue;
            const int fIdx = graph.findModuleIndex(fromVal->asString());
            const int tIdx = graph.findModuleIndex(toVal->asString());
            const int fp = (fromPort && fromPort->isNumber()) ? static_cast<int>(fromPort->asNumber()) : 0;
            const int tp = (toPort && toPort->isNumber()) ? static_cast<int>(toPort->asNumber()) : 0;
            graph.connect(fIdx, fp, tIdx, tp);
        }
    }

    graph.compile();
    res.ok = true;
    return res;
}

} // namespace cowrack
