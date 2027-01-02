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
 * Dependency-free JSON loader for cross-platform CowRack patches (.cowrack / .cowsub).
 *
 * Expected minimal schema:
 * {
 *   "name": "My Patch",
 *   "bpm": 124.0,
 *   "modules": [
 *     { "id": "vco1", "type": "VCO", "params": { "0": 0.0, "1": 0.5 } }
 *   ],
 *   "cables": [
 *     { "from": "vco1", "fromPort": 2, "to": "out1", "toPort": 0 }
 *   ]
 * }
 */
PatchLoadResult loadPatchFromJson(std::string_view json, RackGraph& graph);

} // namespace cowrack
