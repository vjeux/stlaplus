---- MODULE ValueInItselfTwice ----
\* Each definition has the one before twice in it, 20 of them: a pair with a million parts. The compiler went through all of them each time that somebody looked at it, and for a set with two such values as members, it compared each part with each other one.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES v, w
D0 == v
D1 == <<D0, D0>>
D2 == <<D1, D1>>
D3 == <<D2, D2>>
D4 == <<D3, D3>>
D5 == <<D4, D4>>
D6 == <<D5, D5>>
D7 == <<D6, D6>>
D8 == <<D7, D7>>
D9 == <<D8, D8>>
D10 == <<D9, D9>>
D11 == <<D10, D10>>
D12 == <<D11, D11>>
D13 == <<D12, D12>>
D14 == <<D13, D13>>
D15 == <<D14, D14>>
D16 == <<D15, D15>>
D17 == <<D16, D16>>
D18 == <<D17, D17>>
D19 == <<D18, D18>>
D20 == <<D19, D19>>
E0 == v
E1 == {<<1, E0>>, <<2, E0>>}
E2 == {<<1, E1>>, <<2, E1>>}
E3 == {<<1, E2>>, <<2, E2>>}
E4 == {<<1, E3>>, <<2, E3>>}
E5 == {<<1, E4>>, <<2, E4>>}
E6 == {<<1, E5>>, <<2, E5>>}
E7 == {<<1, E6>>, <<2, E6>>}
E8 == {<<1, E7>>, <<2, E7>>}
E9 == {<<1, E8>>, <<2, E8>>}
E10 == {<<1, E9>>, <<2, E9>>}
E11 == {<<1, E10>>, <<2, E10>>}
E12 == {<<1, E11>>, <<2, E11>>}
E13 == {<<1, E12>>, <<2, E12>>}
E14 == {<<1, E13>>, <<2, E13>>}
Init == v = 0 /\ w = 0
Next == v < 3 /\ v' = v + 1 /\ w' = IF v < 9 \/ {D20, D19} = {} \/ {E14, E13} = {} \/ D20 = D19 THEN v ELSE 0
====
