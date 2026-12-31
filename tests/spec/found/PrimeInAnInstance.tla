---- MODULE PrimeInAnInstance ----
\* A module without variables can be used with an operator that asks for the next state in place of its constant, if that comes in as an argument of the instance. Then all of its definitions that come to this operator ask for their arguments in the next state, too, although nothing in their text says so.
EXTENDS Integers, Sequences
VARIABLES n, out
Later(y) == y'
Both(a, b) == a' + b
K(F(_), G(_, _)) == INSTANCE PrimeInAnInstancea WITH Op <- F, Two <- G
Same(y) == y + 1
Sum(a, b) == a + b
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<K(Later, Sum)!D2(n), K(Later, Sum)!D(n), K(Later, Sum)!D(n + 1), K(Later, Sum)!E(n), K(Later, Both)!G(n, 5), K(Same, Sum)!D(n), K(Same, Both)!H(n), K(Later, Sum)!H(n)>>
====
