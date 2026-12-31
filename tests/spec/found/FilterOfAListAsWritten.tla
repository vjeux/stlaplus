---- MODULE FilterOfAListAsWritten ----
\* TLC sorts a list before it goes through it, also for a filter, which a condition that prints shows. A filter and {e : x \in S} are lists of their own.
EXTENDS Integers, Sequences, TLC
VARIABLES x, y
S(n) == {v \in {3, 1, n, 2} : PrintT(<<"s", v>>) /\ v # 7}
D(q) == {v \in DOMAIN q : PrintT(<<"d", v>>) /\ v # "z"}
Init == x = 0 /\ y = ""
Next == x < 4 /\ x' = x + 1 /\ y' = ToString(S(x)) \o ToString({v * 2 : v \in S(x)}) \o ToString(D([c |-> 1, a |-> x, z |-> 2, b |-> 3]))
Inv == PrintT(<<S(x), CHOOSE v \in S(x) : v > 1, {v + 1 : v \in S(x)}, D([c |-> 1, a |-> 2, z |-> 2, b |-> 3])>>) /\ (\E v \in S(x) : PrintT(v) /\ v = 3)
====
