---- MODULE InTwoSets ----
\* A member of both sides of \cup comes twice, and the second side has members that are smaller than some of the first one.
\* The order shows in the trace: it begins with the first initial state whose next state breaks the invariant. If an initial state broke it, TLC would make all of them itself.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, z
Init == x \in ([1..2 -> 1..4] \cup [1..2 -> 0..2]) /\ y \in 0..3 /\ z = 0
Right == ~(z = 1 /\ x[2] = 2 /\ y = 3)
Next == z = 0 /\ z' = 1 /\ UNCHANGED <<x, y>>
====
