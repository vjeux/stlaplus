---- MODULE PagesThatPrint ----
EXTENDS Integers, Sequences, TLC
\* The condition prints: each element has to be asked in each state.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Init == n = 0 /\ s = [size |-> 5, pages |-> <<<<1, 2, 3, 4>>, <<5>>>>]
Next == n < 3 /\ n' = n + 1 /\ s' = Set(s, 2, n)
Inv == {i \in 1..s.size : PrintT(<<n, i>>) /\ Get(s, i) > 9} = {}
====
