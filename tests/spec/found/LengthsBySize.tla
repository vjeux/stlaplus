---- MODULE LengthsBySize ----
\* TLC goes through the sets of a UNION in the order of their sizes. Mostly there are more of the longer sequences, but here there are more of the short ones, so the long ones come first.
\* The order shows in the trace: it begins with the first initial state whose next state breaks the invariant. If an initial state broke it, TLC would make all of them itself.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, z
Init == x \in UNION {[1..1 -> 0..7], [1..2 -> 0..1]} /\ y \in 0..3 /\ z = 0
Right == ~(z = 1 /\ y = 3 /\ x[1] = 1)
Next == z = 0 /\ z' = 1 /\ UNCHANGED <<x, y>>
====
