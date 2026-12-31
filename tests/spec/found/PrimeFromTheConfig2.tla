---- MODULE PrimeFromTheConfig2 ----
\* The configuration puts an operator that asks for the next state in place of a constant or of another definition, and an instance hands that on. The parser doesn't know it.
EXTENDS Integers, Sequences
CONSTANT Op(_)
VARIABLES n, out
Later(y) == y'
Plain(y) == y + 1
Through(y) == Op(y)
J == INSTANCE PrimeFromTheConfig2a
K == INSTANCE PrimeFromTheConfig2a WITH Op <- Plain
L == INSTANCE PrimeFromTheConfig2a WITH Op <- Through
M == INSTANCE PrimeFromTheConfig2a WITH Op <- LAMBDA x : Op(x) + 1
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<J!D(n), K!D(n), L!D(n), M!D(n), J!E(n), M!E(n), L!H(n)>>
====
