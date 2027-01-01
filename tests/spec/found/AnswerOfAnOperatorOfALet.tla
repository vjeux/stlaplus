---- MODULE AnswerOfAnOperatorOfALet ----
\* Op reads k of the definition around it. It is handed on, so it has a mark of its own, and it is called with the same number for another k.
EXTENDS Integers, Sequences, FiniteSets, TLC
Twice(F(_), x) == F(x) + F(x)
D(k) == LET Op(x) == IF x > 0 /\ x < 9 THEN Cardinality({i \in 1..5 : i > k}) + x ELSE 0 IN Op(1) + Op(1) + Twice(Op, 1)
E(k) == LET a == k * 10
            Op(x) == IF x > 0 /\ x < 9 THEN Cardinality({i \in 1..5 : i > x}) + a ELSE 0 IN Op(1) + Op(1) + Twice(Op, 1)
G(k) == LET a == Print(<<"a", k>>, k)
            Op(x) == IF x > 0 /\ x < 9 THEN Cardinality({i \in 1..5 : i > x}) + a ELSE 0 IN Op(1) + Op(1) + Twice(Op, 1)
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(2), D(n), E(1), E(2), E(n), G(1), G(1), G(n)>>
====
