#pragma once

#include "RackGraph.h"

#include <string>
#include <string_view>

namespace cowrack {

struct PatchLoadResult {
    bool ok = false;
    std::string error;
    std::string patchName;
    float bpm = 120.0f;
};

/**
 * Dependency-free JSON loader/serializer for cross-platform CowRack patches (.cowrack / .cowsub).
 * Supports both legacy index-keyed JSON ("from", "fromPort": 2, "params": {"0": 0.5})
 * and canonical string-keyed .cowrack JSON ("fromModuleId", "fromPortId": "saw", "params": {"cutoff": 900.0}).
 */
PatchLoadResult loadPatchFromJson(std::string_view json, RackGraph& graph);

/** Append a .cowsub Sub-Rack onto an existing RackGraph with an ID prefix (does not clear graph). */
PatchLoadResult appendSubRackFromJson(std::string_view json, RackGraph& graph, std::string_view idPrefix = "sub_");

/** Serialize a RackGraph (including captured scenes) into canonical JSON. */
std::string savePatchToJson(const RackGraph& graph, std::string_view patchName = "CowRack Patch", float bpm = 120.0f);

} // namespace cowrack
