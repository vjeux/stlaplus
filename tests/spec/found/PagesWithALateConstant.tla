---- MODULE PagesWithALateConstant ----
EXTENDS Integers, Sequences, TLC
\* The size of a page is a constant in one instance; in the module itself it is a number.
CONSTANT Size
VARIABLES s, n
Get(l, i) == l.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Init == n = 1 /\ s = [size |-> 6, pages |-> <<<<1, 2, 3, 4>>, <<5, 6>>>>]
Next == n < 6 /\ n' = n + 1 /\ s' = [s EXCEPT !.size = Get(s, n)]
Inv == {i \in 1..6 : Get(s, i) > 4} = {5, 6}
====
