---- MODULE WholeWithTLCSet ----
\* Constants and assumptions that count with TLCSet and TLCGet.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
T == \A i \in 1..3 : TLCSet(1, i)
G == {TLCGet(1) + i : i \in 1..2}
H == [i \in 1..2 |-> IF TLCSet(2, i) THEN TLCGet(2) ELSE 0]
ASSUME TLCSet(3, 5)
ASSUME \A i \in 1..3 : TLCSet(3, TLCGet(3) + i) /\ PrintT(TLCGet(3))
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<T, G, H, TLCGet(3)>>
====
