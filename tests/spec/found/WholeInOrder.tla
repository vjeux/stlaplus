---- MODULE WholeInOrder ----
\* Constants and assumptions with loops that print: in which order TLC works everything out, and what it does again.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
Say(n, e) == Print(<<n, e>>, e)
A == LET q == Say("q", 1) r == Say("r", 2) IN {i + r : i \in {3, 1, q}}
B == [i \in {Say("d", 2), 1} |-> LET z == Say("z", i) IN z + z]
C == {i \in 1..4 : PrintT(<<"c", i>>) /\ i % 2 = 0}
D == CHOOSE i \in C : PrintT(<<"ch", i>>) /\ i > 2
ASSUME \A i, j \in {2, 1} : PrintT(<<"as", i, j>>)
ASSUME \E i \in C : i = 4 /\ PrintT(<<"in", A, B>>)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A, B, C, D>>
====
