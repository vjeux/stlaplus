---- MODULE DivisionsThatRoundDown ----
\* Both modules round in their own way below 0, with a divisor that only the state knows.
EXTENDS Naturals
VARIABLES n, a, b, c
I == INSTANCE Integers
Init == n = 0 /\ a = 0 /\ b = 0 /\ c = 0
Next == n < 2000 /\ n' = n + 1 /\ a' = (900 - n) \div (1 + ((n * 7) % 600)) /\ b' = I!\div(900 - n, 1 + ((n * 7) % 600)) /\ c' = (900 - n) % (1 + ((n * 7) % 600))
====
