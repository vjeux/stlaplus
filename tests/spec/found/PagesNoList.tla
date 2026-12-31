---- MODULE PagesNoList ----
EXTENDS Integers, Sequences, TLC
\* What should be the list is a number, and there is no such field; which of the two comes first depends on the state.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Init == n = 1 /\ s \in {[size |-> 1, pages |-> <<<<7>>>>], [size |-> 1, pages |-> 5], [size |-> 1]}
Next == n < 3 /\ n' = Get(s, n) - 5 /\ s' = s
====
