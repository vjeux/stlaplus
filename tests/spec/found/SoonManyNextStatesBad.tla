---- MODULE SoonManyNextStatesBad ----
\* not through the disk
\* compiler: -Dstla.compile.after=5 -Dstla.compile.start=0
\* All first states lead to one that has 12,000 new next states and that is one of the next to be done. So the code finds these already when it looks ahead, before the search goes on. The lists are longer then than those for which the behavior
\* graph got its room. What is said about a step of 70 fair actions has words of its own, so there were places for fewer states than the next round of the search finds.
EXTENDS Naturals
VARIABLE x
Init == x \in 0..32999 \cup {200000}
A0 == x = 0 /\ x' = 1000
A1 == x = 1 /\ x' = 1000
A2 == x = 2 /\ x' = 1000
A3 == x = 3 /\ x' = 1000
A4 == x = 4 /\ x' = 1000
A5 == x = 5 /\ x' = 1000
A6 == x = 6 /\ x' = 1000
A7 == x = 7 /\ x' = 1000
A8 == x = 8 /\ x' = 1000
A9 == x = 9 /\ x' = 1000
A10 == x = 10 /\ x' = 1000
A11 == x = 11 /\ x' = 1000
A12 == x = 12 /\ x' = 1000
A13 == x = 13 /\ x' = 1000
A14 == x = 14 /\ x' = 1000
A15 == x = 15 /\ x' = 1000
A16 == x = 16 /\ x' = 1000
A17 == x = 17 /\ x' = 1000
A18 == x = 18 /\ x' = 1000
A19 == x = 19 /\ x' = 1000
A20 == x = 20 /\ x' = 1000
A21 == x = 21 /\ x' = 1000
A22 == x = 22 /\ x' = 1000
A23 == x = 23 /\ x' = 1000
A24 == x = 24 /\ x' = 1000
A25 == x = 25 /\ x' = 1000
A26 == x = 26 /\ x' = 1000
A27 == x = 27 /\ x' = 1000
A28 == x = 28 /\ x' = 1000
A29 == x = 29 /\ x' = 1000
A30 == x = 30 /\ x' = 1000
A31 == x = 31 /\ x' = 1000
A32 == x = 32 /\ x' = 1000
A33 == x = 33 /\ x' = 1000
A34 == x = 34 /\ x' = 1000
A35 == x = 35 /\ x' = 1000
A36 == x = 36 /\ x' = 1000
A37 == x = 37 /\ x' = 1000
A38 == x = 38 /\ x' = 1000
A39 == x = 39 /\ x' = 1000
A40 == x = 40 /\ x' = 1000
A41 == x = 41 /\ x' = 1000
A42 == x = 42 /\ x' = 1000
A43 == x = 43 /\ x' = 1000
A44 == x = 44 /\ x' = 1000
A45 == x = 45 /\ x' = 1000
A46 == x = 46 /\ x' = 1000
A47 == x = 47 /\ x' = 1000
A48 == x = 48 /\ x' = 1000
A49 == x = 49 /\ x' = 1000
A50 == x = 50 /\ x' = 1000
A51 == x = 51 /\ x' = 1000
A52 == x = 52 /\ x' = 1000
A53 == x = 53 /\ x' = 1000
A54 == x = 54 /\ x' = 1000
A55 == x = 55 /\ x' = 1000
A56 == x = 56 /\ x' = 1000
A57 == x = 57 /\ x' = 1000
A58 == x = 58 /\ x' = 1000
A59 == x = 59 /\ x' = 1000
A60 == x = 60 /\ x' = 1000
A61 == x = 61 /\ x' = 1000
A62 == x = 62 /\ x' = 1000
A63 == x = 63 /\ x' = 1000
A64 == x = 64 /\ x' = 1000
A65 == x = 65 /\ x' = 1000
A66 == x = 66 /\ x' = 1000
A67 == x = 67 /\ x' = 1000
A68 == x = 68 /\ x' = 1000
A69 == x = 69 /\ x' = 1000
Many == x = 1000 /\ x' \in 100001..112000
Lead == x \in 70..32999 /\ x # 1000 /\ x' = 1000
Stay == x > 100000 /\ x' = x
Next == Many \/ Lead \/ Stay \/ A0 \/ A1 \/ A2 \/ A3 \/ A4 \/ A5 \/ A6 \/ A7 \/ A8 \/ A9 \/ A10 \/ A11 \/ A12 \/ A13 \/ A14 \/ A15 \/ A16 \/ A17 \/ A18 \/ A19 \/ A20 \/ A21 \/ A22 \/ A23 \/ A24 \/ A25 \/ A26 \/ A27 \/ A28 \/ A29 \/ A30 \/ A31 \/ A32 \/ A33 \/ A34 \/ A35 \/ A36 \/ A37 \/ A38 \/ A39 \/ A40 \/ A41 \/ A42 \/ A43 \/ A44 \/ A45 \/ A46 \/ A47 \/ A48 \/ A49 \/ A50 \/ A51 \/ A52 \/ A53 \/ A54 \/ A55 \/ A56 \/ A57 \/ A58 \/ A59 \/ A60 \/ A61 \/ A62 \/ A63 \/ A64 \/ A65 \/ A66 \/ A67 \/ A68 \/ A69
Spec == Init /\ [][Next]_x /\ WF_x(Many) /\ WF_x(Lead) /\ WF_x(A0) /\ WF_x(A1) /\ WF_x(A2) /\ WF_x(A3) /\ WF_x(A4) /\ WF_x(A5) /\ WF_x(A6) /\ WF_x(A7) /\ WF_x(A8) /\ WF_x(A9) /\ WF_x(A10) /\ WF_x(A11) /\ WF_x(A12) /\ WF_x(A13) /\ WF_x(A14) /\ WF_x(A15) /\ WF_x(A16) /\ WF_x(A17) /\ WF_x(A18) /\ WF_x(A19) /\ WF_x(A20) /\ WF_x(A21) /\ WF_x(A22) /\ WF_x(A23) /\ WF_x(A24) /\ WF_x(A25) /\ WF_x(A26) /\ WF_x(A27) /\ WF_x(A28) /\ WF_x(A29) /\ WF_x(A30) /\ WF_x(A31) /\ WF_x(A32) /\ WF_x(A33) /\ WF_x(A34) /\ WF_x(A35) /\ WF_x(A36) /\ WF_x(A37) /\ WF_x(A38) /\ WF_x(A39) /\ WF_x(A40) /\ WF_x(A41) /\ WF_x(A42) /\ WF_x(A43) /\ WF_x(A44) /\ WF_x(A45) /\ WF_x(A46) /\ WF_x(A47) /\ WF_x(A48) /\ WF_x(A49) /\ WF_x(A50) /\ WF_x(A51) /\ WF_x(A52) /\ WF_x(A53) /\ WF_x(A54) /\ WF_x(A55) /\ WF_x(A56) /\ WF_x(A57) /\ WF_x(A58) /\ WF_x(A59) /\ WF_x(A60) /\ WF_x(A61) /\ WF_x(A62) /\ WF_x(A63) /\ WF_x(A64) /\ WF_x(A65) /\ WF_x(A66) /\ WF_x(A67) /\ WF_x(A68) /\ WF_x(A69)
P == (x = 105000) ~> (x = 0)
====
