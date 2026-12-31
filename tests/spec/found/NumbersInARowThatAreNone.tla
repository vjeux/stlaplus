---- MODULE NumbersInARowThatAreNone ----
\* In the middle of the steps there is no number, or a constant that is a string; the error names the innermost step.
EXTENDS Integers
CONSTANT N
VARIABLES n, r
Init == n = 1 /\ r = 0
Next == n < 5 /\ n' = n + 1 /\ r' = IF n < 3 THEN (n + 1) * 2 - 3 ELSE ((IF n = 3 THEN "a" ELSE n) + 1) * 2 - 3
Inv == n # 2 \/ {k \in 1..2 : (k + 1) * 2 > 3} = {1, 2}
====
