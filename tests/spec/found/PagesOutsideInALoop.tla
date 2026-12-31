---- MODULE PagesOutsideInALoop ----
EXTENDS Integers, Sequences, TLC
\* One of the elements that a loop asks for isn't there, and the others are.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Init == n = 0 /\ s = [size |-> 6, pages |-> <<<<1, 2, 3, 4>>, <<5, 6>>>>]
Next == n < 5 /\ n' = n + 1 /\ s' = [s EXCEPT !.size = @ + (IF n > 2 THEN 1 ELSE 0)]
Inv == {i \in 1..s.size : Get(s, i) > 9} = {}
====
