---- MODULE FunctionOfItselfAmongItsNames ----
\* A constant is a function that uses itself, so it has itself among its names. Whoever went through all that is in it never came to an end, and took everything for unknown then: a function with a domain that has no list was TLC's in the whole specification.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, a, f
Fact[k \in Nat] == IF k = 0 THEN 1 ELSE (k * Fact[k - 1]) % 1000
Init == n = 0 /\ a = 0 /\ f = [x \in SUBSET {1, 2} |-> 0]
Next == n < 9 /\ n' = n + 1 /\ a' = Fact[n] + f[{1}] /\ f' = [x \in SUBSET {1, 2} |-> Cardinality(x) + n]
Inv == Cardinality(DOMAIN f) = 4 /\ f[{}] <= n
====
