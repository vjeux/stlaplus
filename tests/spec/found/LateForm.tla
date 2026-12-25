---- MODULE LateForm ----
EXTENDS Naturals
VARIABLES n, x
Init == n = 0 /\ x = <<1>>
Next == n < 300 /\ n' = n + 1 /\ x' = IF n < 250 THEN <<1>> ELSE <<1, 2>>
Con == n < 1000
Inv == n >= 0
====
