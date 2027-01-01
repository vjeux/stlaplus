---- MODULE QuietForALoop ----
\* The loops in F: one prints for each member, the other one does not. Only that one may keep its value.
EXTENDS Integers, Sequences, FiniteSets, TLC
F(s) == <<Cardinality({i \in s : PrintT(<<"member", i>>)}), Cardinality({i \in s : \A j \in s : i <= j + 1})>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ out' = <<F({1, 2, 3}), F({1, 2, 3}), F({1, 2})>>
====
