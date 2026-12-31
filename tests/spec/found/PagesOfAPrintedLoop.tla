---- MODULE PagesOfAPrintedLoop ----
EXTENDS Integers, Sequences, TLC
\* The definition is a recursive one, and the loop stands in a LET with a name that is used twice.
VARIABLES s, n
RECURSIVE Get(_, _)
Get(h, i) == h.pages[(i - 1) \div 4 + 1][((i - 1) % 4) + 1]
RECURSIVE Check(_)
Check(t) == LET bad == {i \in 1..t.objs.size : LET o == Get(t.objs, i) IN o.c = "p" /\ o.s.x = "r" /\ ~o.s.h} IN IF bad = {} THEN <<0>> ELSE <<Get(t.objs, CHOOSE i \in bad : \A j \in bad : i <= j).s.v, bad>>
P(v, x, h) == [c |-> "p", s |-> [x |-> x, h |-> h, v |-> v]]
Init == n = 0 /\ s = [objs |-> [size |-> 7, pages |-> <<<<P(1, "o", TRUE), [c |-> "n"], P(3, "r", TRUE), P(4, "f", FALSE)>>, <<[c |-> "n"], P(6, "r", TRUE), P(7, "o", FALSE)>>>>]]
Next == n < 14 /\ n' = n + 1 /\ LET i == (n % 7) + 1 IN s' = [s EXCEPT !.objs.pages[(i - 1) \div 4 + 1][((i - 1) % 4) + 1] = IF n < 7 /\ n % 2 = 0 THEN P(n, "r", FALSE) ELSE [c |-> "n"]]
Inv == n # 13 \/ Check(s) = <<0>>
All == n < 6 \/ Check(s) # <<2, {3, 5, 7}>>
====
