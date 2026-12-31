---- MODULE PrimeThroughALambda ----
\* As PrimeInAnInstance, but the instance puts a LAMBDA or an operator of its own in place of the constant, and only that one calls the operator that the instance gets.
EXTENDS Integers, Sequences
VARIABLES n, out
Later(y) == y'
K(F(_)) == INSTANCE PrimeThroughALambdaa WITH Op <- LAMBDA x : F(x) + 1
Same(y) == y + 1
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<K(Later)!D2(n), K(Later)!D(n), K(Later)!D(n + 1), K(Later)!E(n), K(Same)!D(n), K(Later)!H(n)>>
====
