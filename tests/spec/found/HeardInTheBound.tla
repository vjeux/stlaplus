---- MODULE HeardInTheBound ----
\* The set that a loop goes through prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN Cardinality({i \in Print(<<"bound", k>>, 1..3) : i # k}) ELSE 0
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2)>>
====
