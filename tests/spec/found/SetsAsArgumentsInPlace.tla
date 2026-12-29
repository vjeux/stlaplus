---- MODULE SetsAsArgumentsInPlace ----
\* The same for small definitions, which stand in the place of their call.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
Say(n, k) == IF PrintT(<<n, k>>) THEN {k} ELSE {}
F(s, t) == [t -> s]
X(s, t, u) == u \X s \X t
S(s, t) == t \subseteq s
R(s, t) == [c : t, d : s]
A(k) == LET q == Say("q", k) IN <<F(Say("s", k), Say("t", k)), X(Say("s", k), Say("t", 1), Say("u", 2)), S(q, Say("t", k)), R(Say("r", k), q)>>
B(k) == S(Say("l", k), IF k > 1 THEN 7 ELSE {})
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), IF x < 2 THEN B(x) ELSE 0>>
====
