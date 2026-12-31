---- MODULE PrimeThroughALet ----
\* As PrimeThroughALambda, but the LAMBDA has a LET in it, and the instance gets an operator of a LET that comes to the operator of the definition around it only through another one.
EXTENDS Integers, Sequences
VARIABLES n, out
Later(y) == y'
Same(y) == y + 1
J(H(_)) == INSTANCE PrimeThroughALeta WITH Op <- LAMBDA x : LET G(y) == H(y) + 1 IN G(x) * 2
K(F(_), z) == LET G(y) == F(y) + 1
                  H(y) == G(y) * 2
              IN J(H)!D(z) + J(LAMBDA y : G(y))!E(z) * 100000
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<K(Later, n), K(Same, n), K(Later, n + 1)>>
====
