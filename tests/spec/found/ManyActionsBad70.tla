---- MODULE ManyActionsBad70 ----
\* Fairness of 70 actions: more tests of steps than there is room for beside the number of a state.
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
A35 == x = 35 /\ x' \in {x + 1, x + 2}
A36 == x = 36 /\ x' \in {x + 1, x + 2}
A37 == x = 37 /\ x' \in {x + 1, x + 2}
A38 == x = 38 /\ x' \in {x + 1, x + 2}
A39 == x = 39 /\ x' \in {x + 1, x + 2}
A40 == x = 40 /\ x' \in {x + 1, x + 2}
A41 == x = 41 /\ x' \in {x + 1, x + 2}
A42 == x = 42 /\ x' \in {x + 1, x + 2}
A43 == x = 43 /\ x' \in {x + 1, x + 2}
A44 == x = 44 /\ x' \in {x + 1, x + 2}
A45 == x = 45 /\ x' \in {x + 1, x + 2}
A46 == x = 46 /\ x' \in {x + 1, x + 2}
A47 == x = 47 /\ x' \in {x + 1, x + 2}
A48 == x = 48 /\ x' \in {x + 1, x + 2}
A49 == x = 49 /\ x' \in {x + 1, x + 2}
A50 == x = 50 /\ x' \in {x + 1, x + 2}
A51 == x = 51 /\ x' \in {x + 1, x + 2}
A52 == x = 52 /\ x' \in {x + 1, x + 2}
A53 == x = 53 /\ x' \in {x + 1, x + 2}
A54 == x = 54 /\ x' \in {x + 1, x + 2}
A55 == x = 55 /\ x' \in {x + 1, x + 2}
A56 == x = 56 /\ x' \in {x + 1, x + 2}
A57 == x = 57 /\ x' \in {x + 1, x + 2}
A58 == x = 58 /\ x' \in {x + 1, x + 2}
A59 == x = 59 /\ x' \in {x + 1, x + 2}
A60 == x = 60 /\ x' \in {x + 1, x + 2}
A61 == x = 61 /\ x' \in {x + 1, x + 2}
A62 == x = 62 /\ x' \in {x + 1, x + 2}
A63 == x = 63 /\ x' \in {x + 1, x + 2}
A64 == x = 64 /\ x' \in {x + 1, x + 2}
A65 == x = 65 /\ x' \in {x + 1, x + 2}
A66 == x = 66 /\ x' \in {x + 1, x + 2}
A67 == x = 67 /\ x' \in {x + 1, x + 2}
A68 == x = 68 /\ x' \in {x + 1, x + 2}
A69 == x = 69 /\ x' \in {x + 1, x + 2}
Last == x >= 70 /\ x' = 1
Next == Last \/ A0 \/ A1 \/ A2 \/ A3 \/ A4 \/ A5 \/ A6 \/ A7 \/ A8 \/ A9 \/ A10 \/ A11 \/ A12 \/ A13 \/ A14 \/ A15 \/ A16 \/ A17 \/ A18 \/ A19 \/ A20 \/ A21 \/ A22 \/ A23 \/ A24 \/ A25 \/ A26 \/ A27 \/ A28 \/ A29 \/ A30 \/ A31 \/ A32 \/ A33 \/ A34 \/ A35 \/ A36 \/ A37 \/ A38 \/ A39 \/ A40 \/ A41 \/ A42 \/ A43 \/ A44 \/ A45 \/ A46 \/ A47 \/ A48 \/ A49 \/ A50 \/ A51 \/ A52 \/ A53 \/ A54 \/ A55 \/ A56 \/ A57 \/ A58 \/ A59 \/ A60 \/ A61 \/ A62 \/ A63 \/ A64 \/ A65 \/ A66 \/ A67 \/ A68 \/ A69
Spec == Init /\ [][Next]_x /\ WF_x(A0) /\ WF_x(A1) /\ WF_x(A2) /\ WF_x(A3) /\ WF_x(A4) /\ WF_x(A5) /\ WF_x(A6) /\ WF_x(A7) /\ WF_x(A8) /\ WF_x(A9) /\ WF_x(A10) /\ WF_x(A11) /\ WF_x(A12) /\ WF_x(A13) /\ WF_x(A14) /\ WF_x(A15) /\ WF_x(A16) /\ WF_x(A17) /\ WF_x(A18) /\ WF_x(A19) /\ WF_x(A20) /\ WF_x(A21) /\ WF_x(A22) /\ WF_x(A23) /\ WF_x(A24) /\ WF_x(A25) /\ WF_x(A26) /\ WF_x(A27) /\ WF_x(A28) /\ WF_x(A29) /\ WF_x(A30) /\ WF_x(A31) /\ WF_x(A32) /\ WF_x(A33) /\ WF_x(A34) /\ WF_x(A35) /\ WF_x(A36) /\ WF_x(A37) /\ WF_x(A38) /\ WF_x(A39) /\ WF_x(A40) /\ WF_x(A41) /\ WF_x(A42) /\ WF_x(A43) /\ WF_x(A44) /\ WF_x(A45) /\ WF_x(A46) /\ WF_x(A47) /\ WF_x(A48) /\ WF_x(A49) /\ WF_x(A50) /\ WF_x(A51) /\ WF_x(A52) /\ WF_x(A53) /\ WF_x(A54) /\ WF_x(A55) /\ WF_x(A56) /\ WF_x(A57) /\ WF_x(A58) /\ WF_x(A59) /\ WF_x(A60) /\ WF_x(A61) /\ WF_x(A62) /\ WF_x(A63) /\ WF_x(A64) /\ WF_x(A65) /\ WF_x(A66) /\ WF_x(A67) /\ WF_x(A68) /\ WF_x(A69)
Never == <>[](x >= 70)
====
