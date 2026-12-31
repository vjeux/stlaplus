---- MODULE PrintBehindASmallCall ----
\* TLCEval keeps the value of a constant expression where there is no name around it, as in A, and works it out again where there is one: A in B(1) prints each time.
EXTENDS Integers, TLC
VARIABLES n, out
A == TLCEval(Print(33, 2)) + n
B(q) == A + q
C(q) == B(q) * 2
Init == n = 0 /\ out = 0
Next == n < 3 /\ n' = n + 1 /\ out' = A + B(1) + C(2) + B(n) + A
Inv == B(0) >= 0 /\ A >= 0
====
