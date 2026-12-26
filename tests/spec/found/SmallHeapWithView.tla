---- MODULE SmallHeapWithView ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2, m3
M == {m1, m2, m3}
VARIABLES v0, v1, v2, v3, v6
vars == <<v0, v1, v2, v3, v6>>
A0 == /\ v0' = ~v0
      /\ v1' = (v1 + 1) % 80
      /\ v2' = v2
      /\ v3' = v3
      /\ v6' = v6
A1 == /\ v0' \in BOOLEAN
      /\ v1' = 79
      /\ v2' \in SUBSET v2
      /\ v3' = v3
      /\ v6' = v6
A2 == /\ (0 \notin v2 \/ v1 # 43)
      /\ v0' = v0
      /\ v1' = v1
      /\ \E z6 \in 0..2 : v2' = v2 \cup {z6}
      /\ (IF \E zg \in 1..4 : v6[zg] = 0 THEN v3' = 3 ELSE v3' = v3)
      /\ v6' = v6
A3 == /\ v0' = v0
      /\ v1' = v1
      /\ v2' = v2 \ {2}
      /\ v3' = v3
      /\ v6' = [z9 \in 1..4 |-> v6[4 + 1 - z9]]
A4 == /\ 1 \notin v2
      /\ v0' = ~v0
      /\ v1' = (v1 + 12) % 80
      /\ v2' = v2
      /\ v3' = (v3 + v3) % 10
      /\ \E z13 \in 1..4 : v6' = [v6 EXCEPT ![z13] = (@ + 1) % 3]
A5 == /\ Cardinality(v2) < 1
      /\ v0' = (v0)
      /\ v1' = v1
      /\ v2' = v2
      /\ v3' = v3
      /\ v6' = v6
Init == /\ v0 \in BOOLEAN /\ v1 \in 0..2 /\ v2 = {} /\ v3 = 0 /\ v6 = [zi \in 1..4 |-> 0]
Next == A0 \/ A1 \/ A2 \/ A3 \/ A4 \/ A5
Spec == Init /\ [][Next]_vars
Inv0 == (~(v1 = 53 /\ v3 = 6)) \/ TRUE
Inv1 == ~(FALSE)
Vw == <<v0, v1, v3, v6>>
====
