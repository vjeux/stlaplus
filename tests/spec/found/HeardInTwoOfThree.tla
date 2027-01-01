---- MODULE HeardInTwoOfThree ----
\* Two definitions use one that prints, and one of them also one that does not.
EXTENDS Integers, Sequences, FiniteSets, TLC
P(k) == Print(<<"p", k>>, k)
S(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN {i \in 1..4 : i # k} ELSE {}
A(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN P(k) + Cardinality(S(k)) ELSE 0
B(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN Cardinality(S(k)) + Cardinality(S(k)) ELSE 0
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<A(1), A(1), B(1), B(1), S(1)>>
====
