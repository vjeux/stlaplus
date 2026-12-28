---- MODULE PassedSetWithItsForm ----
\* R gets sets of two kinds, and its form has bits for the members of both and one value for each that they are made of.
\* function R: k ..2, X set, 4 bits, not listed, of 4, n 0..7 gives boolean
EXTENDS Integers
VARIABLES n, v
N == 1..2
E == {y \in {<<1>>} \X N : y[2] = 7 /\ n >= 0}
F == {y \in {<<1, 2>>} \X N : y[2] = 7 /\ n >= 0}
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN n > 4 /\ <<<<1, 3>>, 1>> \in X ELSE R(IF k = 1 THEN X ELSE F, k - 1)
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = IF R(E, n % 3) THEN 1 ELSE 2
====
