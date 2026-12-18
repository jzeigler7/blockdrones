# Legacy Blockdrones reference

The original mod is a separate prototype. Do not access it unless the owner authorizes a targeted investigation. No source audit has been performed for this new project.

| Subsystem | Disposition based on owner recollection |
|---|---|
| Mining and block harvesting | Strongest reuse candidates; worked well, including visual presentation. |
| Colored block interaction lasers / sounds | Preserve concept; inspect when relevant. |
| Ender pearl interaction | Strong reference candidate; fun in earlier combat experiments. |
| Explosive lasers and death explosions | Preserve gameplay concepts, assess implementation and compatibility individually. |
| Combat | Redesign coherently; earlier implementation grew ad hoc. |
| Movement and navigation | Evaluate; old pathfinding often got stuck on walls, corners and buildings; modified A* had performance tradeoffs. |
| Directives | Keep terminology; redesign to support persistent objectives, interruption and hierarchy. |
| Inventory, entity organization and build | No automatic reuse; new requirements and version compatibility govern. |

Prior workflow issues: copy-pasting full files from chat, insufficient repository context, wrong API versions, compilation errors, long conversations and repeated ZIP transfers. The agent should work in the actual repository, verify version-specific APIs, run builds, and maintain durable docs instead.

When authorized to reuse a component, document source files/methods, behavior, dependencies, applicable license/ownership, compatibility, required refactors and validation. Never copy the entire legacy architecture as a shortcut.
