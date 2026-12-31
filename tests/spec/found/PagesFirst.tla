---- MODULE PagesFirst ----
EXTENDS Integers, Sequences, TLC
\* Number 0 and numbers below: \div and % have to be those of Integers.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Init == n = 3 /\ s = [size |-> 6, pages |-> <<<<1, 2, 3, 4>>, <<5, 6>>>>]
Next == n > -6 /\ n' = n - 1 /\ s' = Set(s, 1, Get(s, n))
====
