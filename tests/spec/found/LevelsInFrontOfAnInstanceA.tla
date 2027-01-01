---- MODULE LevelsInFrontOfAnInstanceA ----
EXTENDS Naturals
CONSTANT Limit
VARIABLE v
Apply(Op(_), a) == Op(a)
Small == v <= Limit
RECURSIVE Down(_)
Down(n) == IF n = 0 THEN TRUE ELSE Down(n - 1)
Full == []<>(Apply(LAMBDA k : k = v, Limit) /\ Down(Limit))
====
