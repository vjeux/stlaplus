---- MODULE ErrorBehindALabel ----
\* The list of places in the error has the expression with its label.
EXTENDS Integers, TLC
VARIABLES n
Lab(k) == /\ k >= 0
          /\ here :: (IF k = 2 THEN 7 ELSE TRUE)
Mid(k) == LET y == Lab(k) IN y /\ y
Init == n = 0
Next == n < 4 /\ Mid(n) /\ n' = n + 1
====
