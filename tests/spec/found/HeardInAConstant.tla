---- MODULE HeardInAConstant ----
\* A constant prints once, while the constants get their values. D asks for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
C == Print("constant", {1, 2})
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN {i \in C : i # k} ELSE {}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1)>>
====
