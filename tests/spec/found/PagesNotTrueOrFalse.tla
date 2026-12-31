---- MODULE PagesNotTrueOrFalse ----
EXTENDS Integers, Sequences, TLC
\* For one element the condition is a number.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Init == n = 0 /\ s = [size |-> 6, pages |-> <<<<TRUE, FALSE, TRUE, TRUE>>, <<FALSE, FALSE>>>>]
Next == n < 5 /\ n' = n + 1 /\ s' = IF n = 3 THEN Set(s, 6, 7) ELSE Set(s, n + 1, TRUE)
Inv == {i \in 1..s.size : Get(s, i)} # {} /\ (\E i \in 1..s.size : Get(s, i))
====
