---- MODULE ErrorWithANewModelValue ----
\* TLC goes over an error once more to find the places of the call, with one more worker. TLCModelValue has made a model value by then that no permutation of the symmetry knows, and getting code for that worker failed: the places were missing, and the exit code was another one.
EXTENDS Integers, TLC, TLCExt
CONSTANTS m1, m2, M
VARIABLES n, m
Sym == Permutations(M)
Init == n = 0 /\ m \in M
Next == n < 20 /\ n' = n + 1 /\ m' \in M
Known == TLCModelValue("new") # n
Inv == n = 5 => n.a = 1
====
