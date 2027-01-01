---- MODULE HeardInAConstantWithoutAValue ----
\* C has no value, because it fails at the start. So TLC works it out each time, and it prints before it fails for 2.
EXTENDS Integers, Sequences, FiniteSets, TLC
C(k) == Print(<<"c", k>>, k)
F == C(1) + TLCGet("level")
D(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN F + k ELSE 0
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1)>>
====
