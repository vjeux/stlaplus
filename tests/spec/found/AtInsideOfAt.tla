---- MODULE AtInsideOfAt ----
\* @ stands for the value at the place of the EXCEPT that is around it, also if there is another EXCEPT around that one, or a call or a loop in between.
EXTENDS Integers, Sequences, TLC
VARIABLES x, f
Up(g) == [g EXCEPT ![1] = @ + 1, ![2] = [i \in {@} |-> @][@] * 2]
Init == x = 0 /\ f = [a |-> <<1, <<2, 3>>>>, b |-> [c |-> 5]]
Next == x < 3 /\ x' = x + 1 /\ f' = [f EXCEPT !.a = [@ EXCEPT ![1] = @ + 10, ![2] = [@ EXCEPT ![2] = @ + Len(<<@, @>>)]], !.b = [@ EXCEPT !.c = IF @ > 6 THEN @ - 1 ELSE @ + 1]]
Inv == PrintT(<<x, f, Up(<<x, 3>>), [f EXCEPT !.a[2][1] = @ = 2, !.b.c = \E i \in 0..@ : i = @]>>)
====
