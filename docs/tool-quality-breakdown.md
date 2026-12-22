# Tool quality breakdown

During Tinker Station assembly, the compatibility mod records a snapshot of each required input part: item registry ID, Tinkers material variant when present, Overgeared quality tier or none, and polished state when Overgeared provides it. The snapshot is saved and synchronized as the `tinkers_overgeared:tool_quality_breakdown` data component.

Both native `ToolBuildingRecipe` assembly and the compatibility `MappedPartRecipe` now use the same calculation. Parts without a quality count as zero in the average. If every part has no quality, the result remains neutral: no assembled-quality component, no quality tooltip, and no Overgeared quality stat application. When one or more parts are explicitly unpolished, the existing one-tier penalty is applied once, subtracting one point per required tool part from the quality sum before the final rounded tier is selected.

The tooltip keeps the existing quality-name line and adds per-part identity/material/quality/polish details, the raw average before penalty, whether the unpolished penalty applied, and the final named quality tier. Existing custom-data fields used by attribute modifiers continue to store the post-penalty sum and required part count.

The breakdown is a snapshot from assembly time. It does not change if a tool is later modified or its parts are replaced. The current validation is compilation against the pinned dependencies; in-game checks should confirm line formatting, saved item persistence, client synchronization, mixed qualified/unqualified parts, unpolished penalty display, and neutral all-unqualified assembly.
