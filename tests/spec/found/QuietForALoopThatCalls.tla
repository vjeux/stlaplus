---- MODULE QuietForALoopThatCalls ----
\* The loop calls a definition that prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
Says(k) == IF PrintT(<<"says", k>>) THEN k + 1 ELSE 0
F(s) == <<{i \in s : Says(i) > 2}, {i \in s : i > 2}>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<F({1, 2, 3}), F({1, 2, 3}), F({1, 2})>>
====
