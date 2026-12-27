---- MODULE FirstStateOfATrace ----
EXTENDS Integers, FiniteSets, Sequences, TLC
CONSTANT N
VARIABLES a, b, c, d
Init == /\ a \in [1..4 -> 0..3] /\ b \in SUBSET (1..3) /\ c \in {<<>>, <<1>>, <<2, 1>>} /\ d = [x |-> 0, k |-> {{2, 1}, {}}]
Next == /\ a[1] = N /\ a[2] = 0 /\ Cardinality(b) = 2 /\ Len(c) = 1
        /\ d.x < 3 /\ d' = [d EXCEPT !.x = @ + 1] /\ UNCHANGED <<a, b, c>>
Inv == d.x < 3 \/ a[3] # 1
Never == ~(d.x = 1 /\ a[4] = N)
====
