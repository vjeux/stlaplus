---- MODULE PlainTwo ----
\* Two variables need places for their forms, one after the other.
EXTENDS Naturals, Sequences, FiniteSets
VARIABLES x, y, n

Init == x = {} /\ y = <<>> /\ n = 0
Next == n < 60 /\ n' = n + 1 /\ x' = (IF n = 20 THEN 5..4 ELSE IF n % 3 = 0 THEN {{}} ELSE {{1, n % 4}}) /\ y' = IF n = 40 THEN [i \in 1..0 |-> i] ELSE IF n % 2 = 0 THEN [a |-> {}] ELSE <<x, {n % 5}>>
Odd == ~(n = 38)
====
