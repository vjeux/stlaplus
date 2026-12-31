---- MODULE PagesOutside ----
EXTENDS Integers, Sequences, TLC
\* The number lies outside, in a page that isn't there: the error has to be TLC's.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Init == n = 5 /\ s = [size |-> 6, pages |-> <<<<1, 2, 3, 4>>, <<5, 6>>>>]
Next == n < 12 /\ n' = n + 1 /\ s' = Set(s, 1, Get(s, n))
====
