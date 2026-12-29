---- MODULE DivisorFromTheState ----
\* The code divides by numbers of the state itself, and leaves 0 to TLC. d is 0 every 900 steps, and then nobody may divide, not even where nobody needs the result: that would end the program.
EXTENDS Integers
VARIABLES n, d, a
Init == n = 0 /\ d = 0 /\ a = 0
Next == n < 2000 /\ n' = n + 1 /\ d' = (n * 7) % 900 /\ a' = IF d > 0 THEN (n + 700) % d ELSE 0
====
