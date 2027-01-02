---- MODULE WithinDeep ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
RECURSIVE Down(_)
Down(k) == LET m == k - 1 IN IF k = 0 THEN K ELSE IF k \in 1..5000 /\ m >= 0 THEN Down(m) + 0 * m ELSE 7
====
