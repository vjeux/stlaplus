---- MODULE LettersLate ----
EXTENDS Integers
\* The same as LettersIf, but long enough that the code starts with the default options, too. For TLC's fingerprint both strings are one, so there are 3001 states.
VARIABLES n, m
Init == n = 0 /\ m = "m"
Next == n < 3000 /\ n' = n + 1 /\ \E x \in 1..2 : m' = (IF n < 1500 THEN "m" ELSE IF x = 1 THEN "Ω" ELSE "©")
====
