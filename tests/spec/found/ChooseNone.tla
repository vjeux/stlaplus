---- MODULE ChooseNone ----
EXTENDS Integers
VARIABLES x, r
Init == x = 1 /\ r = 0
Next == x' = (x % 60) + 1 /\ r' = (CHOOSE i \in 1..5 : i = x % 7)
====
