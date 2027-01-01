---- MODULE KeptObjectsThatAreEqual ----
EXTENDS Integers
\* TLC's states have several objects for equal sets. Each of them needs the number of its own set (Terms.also): with that of another one, states are taken for others.
VARIABLES n, v, w, x
C == [a : {3}] \cup [a : {1}]
Init == n = 0 /\ v = [b : [a : {2}]] /\ w = [b : [a : {2}]] /\ x = 0
Next == /\ n < 900 /\ n' = n + 1
        /\ IF n = 500 THEN v' = [b : C] /\ w' = [b : C] /\ x' = 0
           ELSE IF n = 600 THEN v = w /\ UNCHANGED <<v, w>> /\ x' = 0
           ELSE UNCHANGED <<v, w>> /\ \E y \in C : x' = (10 * y.a) + (n % 3)
Inv == n < 700
====
