---- MODULE AnswersOfOthers ----
\* Several definitions with the same arguments, one after the other, while the constants get their values.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(n) == Cardinality({i \in 0..n : \E j \in 0..1 : i > j})
G(n) == {i \in 0..n : \E j \in 0..1 : i > j}
H(n) == [i \in 0..n |-> \E j \in 0..1 : i > j]
A == {F(i) + 10 : i \in 0..3}
B == {G(i) \cup {90} : i \in 0..3}
C == {H(i) : i \in 0..3}
D == {<<H(i), F(i), G(i)>> : i \in 0..3}
Asked(z) == IF z > 90 THEN <<>> ELSE <<A, B, C, D, F(z), G(z), H(z)>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
