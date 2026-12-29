---- MODULE ConstantKeptByTLCsOption ----
\* With this option of its own, TLC puts the value of Op in the place where it looks for C, and not Op itself. Whoever goes through the constants after that can't count on a definition there.
\* compiler: -Dtlc2.tool.impl.SpecProcessor.aggressiveConstantCaching=true
EXTENDS Integers, FiniteSets, TLC
CONSTANTS C, D, F, Srv
VARIABLES x, o
U == UNION {{3, 0}, 1..2}
OpC == IF U = {0, 1, 2, 3} THEN 1 ELSE 2
OpD == {i \in U : i > OpC}
OpF == [i \in 1..2 |-> U]
OpS == {"a", "b"}
Init == x = 0 /\ o = <<>>
Next == x < 4 /\ x' = x + 1 /\ o' = <<C, D, F[1], Cardinality(Srv), CHOOSE i \in U : i > C - 1>>
====
