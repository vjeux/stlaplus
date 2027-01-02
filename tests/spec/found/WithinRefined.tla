---- MODULE WithinRefined ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLE v
T(k) == IF k > 0 /\ k < 9 THEN {i \in 1..6 : i # k} ELSE {}
S(k) == IF k > 0 /\ k < 9 THEN <<T(k), T(k), v, {i \in 1..6 : i # v}>> ELSE <<>>
U(k) == IF k > 0 /\ k < 9 THEN <<S(k), S(k), T(k)>> ELSE <<>>
====
