---- MODULE SetsOfAnIf ----
(* The set of \E is an IF, and one of its ways is a union with a filter over a product, which TLC keeps as it was written. Whoever goes through such a set takes its members in their order, whether TLC has a list of them or not. So the code asks for the members, also behind an IF or a CASE. Before, it asked for the set itself, which has no list, and TLC
   did Take in each state. *)
EXTENDS Integers, Sequences, FiniteSets
CONSTANT Pin
VARIABLES h, n, w
\* count: total: 161 by code, 0 with TLC, entered 1 times, 0 initial states by code
In(x) == \E j \in 1..Len(h) : h[j] = x
Can == {x \in {"a", "b", "c"} : ~In(x)}
Batches == {<<>>} \cup {<<a>> : a \in Can} \cup {s \in Can \X Can : s[1] # s[2]}
Pinned(k) == CASE k = 0 -> {<<"a">>} [] k = 2 -> {<<"b", "c">>} [] OTHER -> Batches
Init == h = <<>> /\ n = 0 /\ w = <<>>
Take == n % 2 = 0 /\ n < 12 /\ w' \in {<<n>>} /\ h' = h /\ n' = n + 1
Put == n % 2 = 1 /\ \E bt \in IF Pin THEN Pinned(n) ELSE Batches : h' = (IF Len(h) > 4 THEN <<>> ELSE h) \o bt /\ n' = n + 1 /\ w' = w
Next == Take \/ Put
Fine == Len(h) <= 6 /\ \A bt \in IF n % 2 = 0 THEN Batches ELSE Pinned(n) : Len(bt) < 3
====
