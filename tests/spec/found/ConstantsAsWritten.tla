---- MODULE ConstantsAsWritten ----
EXTENDS Integers, FiniteSets, TLC, Sequences
CONSTANTS A, B, D, E, F, G, H
VARIABLES n, x
Big == CHOOSE f \in [1..4 -> 1..4] : f[1] + f[2] = 7
ByRandom == [i \in 1..2 |-> IF i = 1 THEN RandomElement(1..5) ELSE 0]
Rng == {0..1, {0, 1}}
Nest == [i \in {2, 1} |-> [z |-> i, a |-> {3, 1, 2}]]
Two == LET q == {3, 1, 2} IN [p |-> q, o |-> q \cup {0}]
Tup == <<1..2, <<2, {"b", "a"}>>>>
Lam == [i \in 1..2 |-> i]
Init == n = 0 /\ x = "0"
Next == n < 3 /\ n' = n + 1 /\ (\/ x' = ToString(<<A, n>>)
                                \/ x' = ToString(B)
                                \/ \E d \in D : x' = ToString(<<d, D>>)
                                \/ x' = ToString(E) /\ E[1].a = {1, 2, 3}
                                \/ x' = ToString(F) /\ F.p # F.o
                                \/ x' = ToString(G)
                                \/ x' = ToString(H) /\ H = <<1, 2>>)
====
