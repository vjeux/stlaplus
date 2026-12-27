---- MODULE OutsideAndWrong ----
\* compiler: -Dstla.compile.infer=false
\* Among many initial states one does not satisfy the invariant, and it lies outside of the constraint. TLC looks at the invariants of an initial state before it looks at the constraints, so that is an error, and it comes at this state.
EXTENDS Integers
VARIABLES x, y
Init == x \in 0..99 /\ y \in 0..99
Next == FALSE /\ UNCHANGED <<x, y>>
Inside == x < 50
Right == x # 70 \/ y # 33
====
