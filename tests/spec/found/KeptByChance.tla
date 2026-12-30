---- MODULE KeptByChance ----
\* A function that TLC keeps as it was written, with a number by chance in it. It is worked out for each use, so nothing that asks it may be kept: neither the members of a constant filter nor the answer of a definition.
EXTENDS Integers, FiniteSets, TLC
VARIABLES x, out
Fun == [i \in Int |-> RandomElement(0..9)]
K == {f \in [0..1 -> 0..3] : Fun[f[0]] > 4}
L == {f \in K : Fun[f[1]] > 2}
D(S) == {n \in 0..5 : \E m \in S : Fun[m] > n /\ Fun[m] < n + 6}
Two == <<K, {D({1, 2}), D({1, 2})}>>
Init == x = 0 /\ out = 0
Next == x < 6 /\ x' = x + 1 /\ out' = <<{f[0] + f[1] : f \in K}, {f[1] : f \in K}, {f[0] : f \in L}, {f[1] : f \in L}, D({1, 2}), D({1, 2}), D({2, 1}), D({3}), D({3}), {f[1] : f \in Two[1]}, RandomElement(0..99)>>
====
