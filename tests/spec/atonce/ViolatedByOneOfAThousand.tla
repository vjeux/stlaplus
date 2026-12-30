---- MODULE ViolatedByOneOfAThousand ----
\* The first state has a thousand next states, and the last one is violated. Each of the others goes through all thousand numbers. 1.27.0 to 1.31.0 guessed what the first state costs from the others, and waited 0.2 seconds.
EXTENDS Integers
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 40 /\ n' = n + 1 /\ k' \in {j \in 1..1024 : n = 0 \/ j = k}
Inv == ~(n = 1 /\ k = 1024)
====
