---- MODULE PagesInAnInstance ----
EXTENDS Integers, Sequences, TLC
\* An instance puts something in place of the variable, and the size of a page is a constant that is another one there.
VARIABLES s, n
---- MODULE InPagesInAnInstance ----
EXTENDS Integers, Sequences
CONSTANT Size
VARIABLE h
Get(l, i) == l.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Bad == {i \in 1..h.size : Get(h, i) = 0}
====
A == INSTANCE InPagesInAnInstance WITH Size <- 4, h <- s
B == INSTANCE InPagesInAnInstance WITH Size <- 2, h <- [s EXCEPT !.pages = <<<<0, 1>>, <<n, 0>>, <<0, 1>>>>]
Init == n = 0 /\ s = [size |-> 6, pages |-> <<<<1, 0, 3, 4>>, <<5, 0>>>>]
Next == n < 4 /\ n' = n + 1 /\ s' = [s EXCEPT !.pages[1][n + 1] = 0]
Inv == Print(<<n, A!Bad, B!Bad, A!Bad, B!Bad>>, TRUE)
====
