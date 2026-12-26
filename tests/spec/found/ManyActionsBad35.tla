---- MODULE ManyActionsBad35 ----
\* Fairness of 35 actions: more tests of steps than there is room for beside the number of a state.
EXTENDS Naturals
VARIABLE x
Init == x \in 0..1
A0 == x = 0 /\ x' \in {x + 1, x + 2}
A1 == x = 1 /\ x' \in {x + 1, x + 2}
A2 == x = 2 /\ x' \in {x + 1, x + 2}
A3 == x = 3 /\ x' \in {x + 1, x + 2}
A4 == x = 4 /\ x' \in {x + 1, x + 2}
A5 == x = 5 /\ x' \in {x + 1, x + 2}
A6 == x = 6 /\ x' \in {x + 1, x + 2}
A7 == x = 7 /\ x' \in {x + 1, x + 2}
A8 == x = 8 /\ x' \in {x + 1, x + 2}
A9 == x = 9 /\ x' \in {x + 1, x + 2}
A10 == x = 10 /\ x' \in {x + 1, x + 2}
A11 == x = 11 /\ x' \in {x + 1, x + 2}
A12 == x = 12 /\ x' \in {x + 1, x + 2}
A13 == x = 13 /\ x' \in {x + 1, x + 2}
A14 == x = 14 /\ x' \in {x + 1, x + 2}
A15 == x = 15 /\ x' \in {x + 1, x + 2}
A16 == x = 16 /\ x' \in {x + 1, x + 2}
A17 == x = 17 /\ x' \in {x + 1, x + 2}
A18 == x = 18 /\ x' \in {x + 1, x + 2}
A19 == x = 19 /\ x' \in {x + 1, x + 2}
A20 == x = 20 /\ x' \in {x + 1, x + 2}
A21 == x = 21 /\ x' \in {x + 1, x + 2}
A22 == x = 22 /\ x' \in {x + 1, x + 2}
A23 == x = 23 /\ x' \in {x + 1, x + 2}
A24 == x = 24 /\ x' \in {x + 1, x + 2}
A25 == x = 25 /\ x' \in {x + 1, x + 2}
A26 == x = 26 /\ x' \in {x + 1, x + 2}
A27 == x = 27 /\ x' \in {x + 1, x + 2}
A28 == x = 28 /\ x' \in {x + 1, x + 2}
A29 == x = 29 /\ x' \in {x + 1, x + 2}
A30 == x = 30 /\ x' \in {x + 1, x + 2}
A31 == x = 31 /\ x' \in {x + 1, x + 2}
A32 == x = 32 /\ x' \in {x + 1, x + 2}
A33 == x = 33 /\ x' \in {x + 1, x + 2}
A34 == x = 34 /\ x' \in {x + 1, x + 2}
Last == x >= 35 /\ x' = 1
Next == Last \/ A0 \/ A1 \/ A2 \/ A3 \/ A4 \/ A5 \/ A6 \/ A7 \/ A8 \/ A9 \/ A10 \/ A11 \/ A12 \/ A13 \/ A14 \/ A15 \/ A16 \/ A17 \/ A18 \/ A19 \/ A20 \/ A21 \/ A22 \/ A23 \/ A24 \/ A25 \/ A26 \/ A27 \/ A28 \/ A29 \/ A30 \/ A31 \/ A32 \/ A33 \/ A34
Spec == Init /\ [][Next]_x /\ WF_x(A0) /\ WF_x(A1) /\ WF_x(A2) /\ WF_x(A3) /\ WF_x(A4) /\ WF_x(A5) /\ WF_x(A6) /\ WF_x(A7) /\ WF_x(A8) /\ WF_x(A9) /\ WF_x(A10) /\ WF_x(A11) /\ WF_x(A12) /\ WF_x(A13) /\ WF_x(A14) /\ WF_x(A15) /\ WF_x(A16) /\ WF_x(A17) /\ WF_x(A18) /\ WF_x(A19) /\ WF_x(A20) /\ WF_x(A21) /\ WF_x(A22) /\ WF_x(A23) /\ WF_x(A24) /\ WF_x(A25) /\ WF_x(A26) /\ WF_x(A27) /\ WF_x(A28) /\ WF_x(A29) /\ WF_x(A30) /\ WF_x(A31) /\ WF_x(A32) /\ WF_x(A33) /\ WF_x(A34)
Never == <>[](x >= 35)
====
