---- MODULE Sm5 ----
EXTENDS Naturals
VARIABLES a, b, c, d, h
Init == a = 0 /\ b = 0 /\ c = 0 /\ d = 0 /\ h = [i \in 0..100 |-> {j \in 0..60 : j # i % 60}]
Next == \/ a < 13 /\ a' = a + 1 /\ UNCHANGED <<b, c, d, h>>
        \/ b < 13 /\ b' = b + 1 /\ UNCHANGED <<a, c, d, h>>
        \/ c < 13 /\ c' = c + 1 /\ UNCHANGED <<a, b, d, h>>
        \/ d < 13 /\ d' = d + 1 /\ UNCHANGED <<a, b, c, h>>
====
