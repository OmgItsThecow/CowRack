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

namespace {

bool isNumericKey(const std::string& s) {
    if (s.empty()) return false;
    for (char c : s) {
        if (!std::isdigit(static_cast<unsigned char>(c))) return false;
    }
    return true;
}

int resolveParamIndex(ModuleType type, const std::string& key) {
    if (isNumericKey(key)) return std::atoi(key.c_str());

    // Canonical string parameter names shared by Android, Desktop, and iOS .cowrack patches
    switch (type) {
        case ModuleType::OUT:
            if (key == "volume" || key == "gain") return 0;
            if (key == "drive") return 1;
            break;
        case ModuleType::CLOCK:
            if (key == "bpm") return 0;
            if (key == "div" || key == "mult") return 1;
            if (key == "swing") return 2;
            break;
        case ModuleType::VCO:
            if (key == "freq" || key == "tune" || key == "semi") return 0;
            if (key == "fmAmt" || key == "fm") return 1;
            if (key == "pw" || key == "pulseWidth") return 2;
            if (key == "pwmAmt" || key == "pwm") return 3;
            if (key == "drift") return 4;
            break;
        case ModuleType::SUPERSAW:
            if (key == "waves" || key == "voices") return 0;
            if (key == "detune") return 1;
            if (key == "gain" || key == "mix") return 2;
            if (key == "sub") return 3;
            break;
        case ModuleType::FM_OP:
            if (key == "ratio") return 0;
            if (key == "index") return 1;
            if (key == "gain" || key == "level") return 2;
            if (key == "fb" || key == "feedback") return 3;
            break;
        case ModuleType::PLUCK:
            if (key == "decay" || key == "damping") return 0;
            if (key == "damp" || key == "brightness") return 1;
            if (key == "modal" || key == "body") return 2;
            break;
        case ModuleType::WT_VCO:
            if (key == "pos" || key == "morph") return 0;
            if (key == "fold" || key == "wavefold") return 1;
            if (key == "bank") return 2;
            break;
        case ModuleType::VCF:
            if (key == "cutoff" || key == "freq") return 0;
            if (key == "res" || key == "resonance") return 1;
            if (key == "cvAmt" || key == "envAmt") return 2;
            if (key == "drive") return 3;
            if (key == "mode") return 4;
            break;
        case ModuleType::VCA:
            if (key == "gain" || key == "level") return 0;
            if (key == "bias" || key == "offset") return 1;
            break;
        case ModuleType::ENV:
            if (key == "a" || key == "attack") return 0;
            if (key == "d" || key == "decay") return 1;
            if (key == "s" || key == "sustain") return 2;
            if (key == "r" || key == "release") return 3;
            break;
        case ModuleType::LFO:
            if (key == "rate" || key == "freq") return 0;
            if (key == "depth" || key == "amp") return 1;
            if (key == "wave" || key == "shape") return 2;
            break;
        case ModuleType::FX_DLY1:
            if (key == "time" || key == "timeL") return 0;
            if (key == "timeR") return 1;
            if (key == "fb" || key == "feedback") return 2;
            if (key == "pingPong") return 3;
            if (key == "damp" || key == "dampHz") return 4;
            if (key == "mix") return 5;
            break;
        case ModuleType::FX_RVB1:
            if (key == "size") return 0;
            if (key == "damp") return 1;
            if (key == "width") return 2;
            if (key == "mix") return 3;
            break;
        case ModuleType::FX_RVB2:
            if (key == "decay" || key == "size") return 0;
            if (key == "shimmer" || key == "shim") return 1;
            if (key == "mix") return 2;
            if (key == "mod") return 3;
            if (key == "damp") return 4;
            break;
        case ModuleType::FX_DIST:
            if (key == "drive") return 0;
            if (key == "mix") return 1;
            if (key == "tone") return 2;
            break;
        case ModuleType::EQ_COMP:
            if (key == "thresh" || key == "threshold") return 0;
            if (key == "ratio") return 1;
            if (key == "makeup") return 2;
            if (key == "low" || key == "lowDb") return 3;
            if (key == "lowMid" || key == "lowMidDb") return 4;
            if (key == "highMid" || key == "highMidDb") return 5;
            if (key == "high" || key == "highDb") return 6;
            break;
        case ModuleType::MIX_4:
            if (key == "ch1") return 0;
            if (key == "ch2") return 1;
            if (key == "ch3") return 2;
            if (key == "ch4") return 3;
            break;
        case ModuleType::EUCLID:
            if (key == "steps") return 0;
            if (key == "fills" || key == "pulses") return 1;
            if (key == "rotate") return 2;
            break;
        case ModuleType::SEQ_STEP:
            if (key.size() == 2 && key[0] == 's' && key[1] >= '1' && key[1] <= '8') {
                return key[1] - '1';
            }
            if (key == "length" || key == "steps") return 8;
            break;
        default:
            break;
    }
    return 0;
}

int resolvePortIndex(ModuleType type, const std::string& portName, bool isOutput) {
    if (isNumericKey(portName)) return std::atoi(portName.c_str());

    if (isOutput) {
        if (type == ModuleType::VCO) {
            if (portName == "sin" || portName == "sine") return 0;
            if (portName == "tri") return 1;
            if (portName == "saw" || portName == "out") return 2;
            if (portName == "pls" || portName == "sqr" || portName == "pulse") return 3;
        }
        if (type == ModuleType::VCF) {
            if (portName == "lp" || portName == "out") return 0;
            if (portName == "bp") return 1;
            if (portName == "hp") return 2;
            if (portName == "notch") return 3;
        }
        if (portName == "out" || portName == "outL" || portName == "l" || portName == "cv" || portName == "clk") return 0;
        if (portName == "outR" || portName == "r" || portName == "gate" || portName == "div2") return 1;
        if (portName == "vel") return 2;
        return 0;
    } else {
        if (portName == "in" || portName == "inL" || portName == "in1" || portName == "pitch" || portName == "clk" || portName == "gate") return 0;
        if (portName == "inR" || portName == "in2" || portName == "cv" || portName == "fm" || portName == "trig" || portName == "rst") return 1;
        if (portName == "in3" || portName == "sc" || portName == "scIn" || portName == "res" || portName == "pwm") return 2;
        if (portName == "in4" || portName == "sync") return 3;
        return 0;
    }
}

std::string escapeJson(std::string_view s) {
    std::string out;
    out.reserve(s.size() + 4);
    for (char c : s) {
        switch (c) {
            case '"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\n': out += "\\n"; break;
            case '\r': out += "\\r"; break;
            case '\t': out += "\\t"; break;
            default: out.push_back(c); break;
        }
    }
    return out;
}

PatchLoadResult loadIntoGraph(std::string_view json, RackGraph& graph, bool clearFirst, std::string_view idPrefix) {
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

    if (clearFirst) {
        graph.clear();
    }

    if (const auto* name = root.find("name"); name && name->isString()) {
        res.patchName = name->asString();
    }
    if (const auto* bpm = root.find("bpm"); bpm && bpm->isNumber()) {
        res.bpm = static_cast<float>(bpm->asNumber());
    }

    std::map<std::string, int> localIdMap;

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
            const std::string fullId = std::string(idPrefix) + idVal->asString();
            const int modIdx = graph.addModule(fullId, type);
            localIdMap[idVal->asString()] = modIdx;
            if (const auto* params = m.find("params"); params && params->isObject()) {
                for (const auto& [k, v] : params->asObject()) {
                    if (v.isNumber()) {
                        const int pIdx = resolveParamIndex(type, k);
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
            if (!fromVal) fromVal = c.find("fromModuleId");
            const auto* toVal = c.find("to");
            if (!toVal) toVal = c.find("toModuleId");
            const auto* fromPort = c.find("fromPort");
            if (!fromPort) fromPort = c.find("fromPortId");
            const auto* toPort = c.find("toPort");
            if (!toPort) toPort = c.find("toPortId");
            if (!fromVal || !fromVal->isString() || !toVal || !toVal->isString()) continue;

            auto findIdx = [&](const std::string& rawId) -> int {
                const auto it = localIdMap.find(rawId);
                if (it != localIdMap.end()) return it->second;
                return graph.findModuleIndex(rawId);
            };
            const int fIdx = findIdx(fromVal->asString());
            const int tIdx = findIdx(toVal->asString());
            if (fIdx < 0 || tIdx < 0) continue;

            const ModuleType fromType = graph.moduleAt(static_cast<size_t>(fIdx)).type;
            const ModuleType toType = graph.moduleAt(static_cast<size_t>(tIdx)).type;

            int fp = 0;
            if (fromPort) {
                if (fromPort->isNumber()) fp = static_cast<int>(fromPort->asNumber());
                else if (fromPort->isString()) fp = resolvePortIndex(fromType, fromPort->asString(), true);
            }
            int tp = 0;
            if (toPort) {
                if (toPort->isNumber()) tp = static_cast<int>(toPort->asNumber());
                else if (toPort->isString()) tp = resolvePortIndex(toType, toPort->asString(), false);
            }
            graph.connect(fIdx, fp, tIdx, tp);
        }
    }

    // Optional scene snapshots ("snapshots" or "scenes")
    const JsonValue* scenesVal = root.find("snapshots");
    if (!scenesVal) scenesVal = root.find("scenes");
    if (clearFirst && scenesVal && scenesVal->isArray()) {
        int slot = 0;
        for (const auto& sc : scenesVal->asArray()) {
            if (slot >= kMaxScenes) break;
            if (!sc.isObject()) { ++slot; continue; }
            SceneSnapshot snap;
            snap.populated = true;
            if (const auto* sn = sc.find("name"); sn && sn->isString()) snap.name = sn->asString();
            if (const auto* sp = sc.find("params"); sp && sp->isObject()) {
                for (const auto& [modId, modParams] : sp->asObject()) {
                    const int mIdx = graph.findModuleIndex(modId);
                    if (mIdx < 0 || !modParams.isObject()) continue;
                    const ModuleType mType = graph.moduleAt(static_cast<size_t>(mIdx)).type;
                    for (const auto& [pk, pv] : modParams.asObject()) {
                        if (pv.isNumber()) {
                            snap.entries.push_back({mIdx, resolveParamIndex(mType, pk), static_cast<float>(pv.asNumber())});
                        }
                    }
                }
            }
            if (!snap.entries.empty()) {
                graph.setScene(slot, std::move(snap));
            }
            ++slot;
        }
    }

    graph.compile();
    res.ok = true;
    return res;
}

} // namespace

PatchLoadResult loadPatchFromJson(std::string_view json, RackGraph& graph) {
    return loadIntoGraph(json, graph, true, "");
}

PatchLoadResult appendSubRackFromJson(std::string_view json, RackGraph& graph, std::string_view idPrefix) {
    return loadIntoGraph(json, graph, false, idPrefix);
}

std::string savePatchToJson(const RackGraph& graph, std::string_view patchName, float bpm) {
    std::string out;
    out.reserve(4096);
    out += "{\n";
    out += "  \"name\": \"" + escapeJson(patchName) + "\",\n";
    out += "  \"bpm\": " + std::to_string(bpm) + ",\n";
    out += "  \"modules\": [\n";
    for (size_t i = 0; i < graph.moduleCount(); ++i) {
        const auto& m = graph.moduleAt(i);
        out += "    { \"id\": \"" + escapeJson(m.id) + "\", \"type\": \"" + std::string(moduleTypeName(m.type)) + "\", \"params\": {";
        bool firstParam = true;
        if (m.dsp) {
            const int pCount = m.dsp->paramCount();
            for (int p = 0; p < pCount; ++p) {
                if (!m.dsp->hasParam(p)) continue;
                if (!firstParam) out += ", ";
                firstParam = false;
                out += "\"" + std::to_string(p) + "\": " + std::to_string(m.dsp->getParam(p, 0.0f));
            }
        }
        out += "} }";
        if (i + 1 < graph.moduleCount()) out += ",";
        out += "\n";
    }
    out += "  ],\n";
    out += "  \"cables\": [\n";
    for (size_t i = 0; i < graph.cableCount(); ++i) {
        const auto& c = graph.cableAt(i);
        const std::string& fromId = graph.moduleAt(static_cast<size_t>(c.fromModule)).id;
        const std::string& toId = graph.moduleAt(static_cast<size_t>(c.toModule)).id;
        out += "    { \"from\": \"" + escapeJson(fromId) + "\", \"fromPort\": " + std::to_string(c.fromPort)
            + ", \"to\": \"" + escapeJson(toId) + "\", \"toPort\": " + std::to_string(c.toPort) + " }";
        if (i + 1 < graph.cableCount()) out += ",";
        out += "\n";
    }
    out += "  ]\n";
    out += "}\n";
    return out;
}

} // namespace cowrack
