---- MODULE PrimeOfAPrimeByTheConfiguration ----
EXTENDS Integers
\* SANY refuses x'', but here the configuration makes one. TLC has no state there, and a function keeps the state in which it was made, so TLC fails although nobody asks that state for anything (Compiler.Uses.primes).
VARIABLES n, out
Now == IF n < 0 THEN 1 ELSE n
Later == [y \in 1..2 |-> y]'
Init == n = 0 /\ out = 0
Next == n < 600 /\ n' = n + 1 /\ out' = IF n < 500 THEN 0 ELSE Now'
====
