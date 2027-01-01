---- MODULE QuietInst ----
EXTENDS Integers, TLC
CONSTANT K, Op(_)
In(k) == IF k > 0 /\ k < 9 THEN Op(k) + K + 0 * k ELSE 0
Own(k) == IF k > 0 /\ k < 9 THEN {i \in 1..9 : i # k + K} ELSE {}
====
