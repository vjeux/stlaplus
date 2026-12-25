---- MODULE ManyNext ----
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
Next == \E a \in 1..30 : \E b, c \in 1..60 : x' = (a * b + c) % 10 /\ y' = (x + b) % 7
====
