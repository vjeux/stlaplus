---- MODULE L800 ----
EXTENDS Naturals
VARIABLE x
RECURSIVE op(_)
op(n) == IF n = 0 THEN <>(x = 0) ELSE op(n - 1)
Init == x = 0
Next == x' = x
P == op(800)
====
