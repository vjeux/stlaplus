---- MODULE PagesOtherSize ----
EXTENDS Integers, Sequences, TLC
\* Two sizes that differ: that is no list in pages. And numbers that don't begin at 1.
VARIABLES s, n
A(h, i) == h.pages[(i - 1) \div 3 + 1][((i - 1) % 2) + 1]
B(h, i) == h.pages[(i - 2) \div 3 + 1][((i - 2) % 3) + 1]
C(h, i) == h.pages[(i - 1) \div 3 + 1][((i - 2) % 3) + 1]
Init == n = 2 /\ s = [size |-> 6, pages |-> <<<<1, 2, 3>>, <<4, 5, 6>>>>]
Next == n < 6 /\ n' = n + 1 /\ s' = [s EXCEPT !.pages[1][1] = A(s, n) + 10 * B(s, n) + 100 * C(s, n)]
Inv == {i \in 2..n : B(s, i) > 3} = {i \in 2..n : i > 4} \/ n < 6
====
