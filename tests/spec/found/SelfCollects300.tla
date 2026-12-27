---- MODULE SelfCollects300 ----
EXTENDS Integers, FiniteSets
VARIABLES n, d, s
RECURSIVE F(_, _)
F(k, T) == IF k <= 0 THEN T ELSE F(k - 1, T \cup {k})
Init == n = 0 /\ d = {} /\ s = {1, 2}
Next == n < 400 /\ n' = n + 1 /\ s' = {x \in 0..3 : x # n % 4} /\ d' = F(n % 300, s)
====
