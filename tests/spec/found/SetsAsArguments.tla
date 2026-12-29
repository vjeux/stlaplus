---- MODULE SetsAsArguments ----
\* What a definition with [t -> s], t \X s and t \subseteq s asks for first: its arguments print, and come in this order.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
Say(n, k) == IF PrintT(<<n, k>>) THEN {k} ELSE {}
More(k) == (IF k = 1 THEN 1 ELSE 2) + (IF k = 2 THEN 1 ELSE 2) + (IF k = 3 THEN 1 ELSE 2) + (IF k = 4 THEN 1 ELSE 2) + (IF k = 5 THEN 1 ELSE 2) + (IF k = 6 THEN 1 ELSE 2)
Sub(s, t, k) == IF t \subseteq s THEN (IF k = 1 THEN 1 ELSE 2) + (IF k = 2 THEN 1 ELSE 2) + (IF k = 3 THEN 1 ELSE 2) + (IF k = 4 THEN 1 ELSE 2) ELSE 0 - (IF k = 1 THEN 1 ELSE 2)
Fcn(s, t, k) == Cardinality([t -> s]) + (IF k = 1 THEN 1 ELSE 2) + (IF k = 2 THEN 1 ELSE 2) + (IF k = 3 THEN 1 ELSE 2) + (IF k = 4 THEN 1 ELSE 2)
Fcn2(s, t, u) == IF [t -> s] = {} THEN 0 ELSE Cardinality(u) + Cardinality([t -> s]) + (IF s = {1} THEN 1 ELSE 2) + (IF s = {2} THEN 1 ELSE 2) + (IF s = {3} THEN 1 ELSE 2)
Tup(s, t, u) == IF u \in (t \X s) THEN (IF s = {1} THEN 1 ELSE 2) + (IF s = {2} THEN 1 ELSE 2) + (IF s = {3} THEN 1 ELSE 2) + (IF s = {4} THEN 1 ELSE 2) ELSE 0
A(k) == <<Sub(Say("s", k), Say("t", 1), k), Fcn(Say("s", k), Say("t", 1), k), Fcn2(Say("s", k), Say("t", 2), Say("u", 3)), Tup(Say("s", k), Say("t", 2), CHOOSE q \in {<<2, k>>} : PrintT("q"))>>
Beside(s, t, u) == <<[t -> s], u, (IF s = {1} THEN 1 ELSE 2) + (IF s = {2} THEN 1 ELSE 2) + (IF s = {3} THEN 1 ELSE 2) + (IF s = {4} THEN 1 ELSE 2)>>
Beside2(s, t, u) == {t \X s, u, IF s = {1} THEN {} ELSE IF s = {2} THEN {} ELSE IF s = {3} THEN {} ELSE IF s = {4} THEN {} ELSE {}}
E(k) == <<Beside(Say("s", k), Say("t", 1), Say("u", 2)), Cardinality(Beside2(Say("s", k), Say("t", 1), {<<1, k>>}))>>
B(k) == Sub(Say("l", k), IF k > 1 THEN 7 ELSE {}, k)
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), E(x), IF x < 2 THEN B(x) ELSE 0>>
====
