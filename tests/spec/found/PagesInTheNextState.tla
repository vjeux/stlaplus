---- MODULE PagesInTheNextState ----
EXTENDS Integers, Sequences, TLC
\* The same loop in this state, in the next one, and inside of ENABLED.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Bad(h) == {i \in 1..h.size : Get(h, i) = 0}
Init == n = 0 /\ s = [size |-> 6, pages |-> <<<<1, 0, 3, 4>>, <<5, 0>>>>]
Step == n < 6 /\ n' = n + 1 /\ s' = Set(s, n + 1, IF n % 2 = 0 THEN 0 ELSE 1)
Next == Step /\ Bad(s') # Bad(s) \cup {9}
Inv == n = 6 \/ ENABLED (Step /\ Bad(s') # Bad(s))
====
