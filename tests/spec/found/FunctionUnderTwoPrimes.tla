---- MODULE FunctionUnderTwoPrimes ----
\* TLC keeps a copy of the state in each function. Under two primes there is none, and it ends with an error, also if the same function was made before.
EXTENDS Integers
VARIABLES n, out
V(k) == [y \in 1..3 |-> y + k]
Now == n
Later == (V(3))' = <<4, 5, 6>>
Init == n = 0 /\ out = 0
Next == n < 30 /\ V(3) = <<4, 5, 6>> /\ n' = n + 1 /\ out' = (IF n > 20 THEN Now' ELSE 0)
====
