---- MODULE PrimeFromTheConfig2a ----
EXTENDS Integers, Sequences
CONSTANT Op(_)
D2(x) == Op(x) + x * 100
D(x) == D2(x) + D2(x + 1) * 10000
E(x) == LET y == x + 7 IN Op(y) + y * 100
Map(F(_), s) == [i \in 1..Len(s) |-> F(s[i])]
H(x) == Map(Op, <<x, x + 1>>)[2] + Map(LAMBDA q : Op(q) + q * 100, <<x, x + 3>>)[1] * 10000
====
