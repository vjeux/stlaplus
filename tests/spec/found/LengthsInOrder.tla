---- MODULE LengthsInOrder ----
\* Sequences of several lengths with a filter: TLC has the short ones first.
\* The order shows in the trace: it begins with the first initial state whose next state breaks the invariant. If an initial state broke it, TLC would make all of them itself.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, z
Seqs == UNION {[1..n -> 0..2] : n \in 1..4}
Init == x \in {s \in Seqs : Len(s) # 3 \/ s[1] = 0} /\ y \in 0..3 /\ z = 0
Right == ~(z = 1 /\ Len(x) \in {2, 4} /\ x[1] = 1 /\ y = 2)
Next == z = 0 /\ z' = 1 /\ UNCHANGED <<x, y>>
====
