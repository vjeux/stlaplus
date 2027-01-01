---- MODULE HeardInst ----
EXTENDS Integers
CONSTANT Op(_)
In(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN Op(k) + 0 * k ELSE 0
Own(k) == IF k > 0 /\ k < 9 /\ k # 7 THEN {i \in 1..9 : i # k} ELSE {}
====
