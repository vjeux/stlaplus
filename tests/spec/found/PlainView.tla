---- MODULE PlainView ----
\* The same with a VIEW: a variable outside of the view can have another form each time.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y, n
Init == x = {} /\ y = 1..0 /\ n = 0
Next == /\ n < 6 /\ n' = n + 1 /\ y' = IF n % 2 = 0 THEN x ELSE y
        /\ \/ x' = {} \/ x' = 1..0 \/ x' = {1} \/ x' = 1..1 \/ x' = {n, 2}
View == <<x, n>>
Odd == ~(n = 6 /\ x = {1} /\ y = {})
====
