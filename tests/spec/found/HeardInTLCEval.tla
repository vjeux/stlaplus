---- MODULE HeardInTLCEval ----
\* TLCEval keeps the value of a constant expression: then it prints only once. An argument is no constant.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN TLCEval(Print(<<"eval", k>>, k)) + k ELSE 0
E(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN TLCEval({i \in 1..5 : i # k}) ELSE {}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), E(1), E(1)>>
====
