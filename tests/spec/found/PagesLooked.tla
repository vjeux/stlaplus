---- MODULE PagesLooked ----
EXTENDS Integers, Sequences, TLC
\* A list in pages: one element is looked for, one is changed, and all are asked, also with the first and the last one of a page.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Bad(t) == {i \in 1..t.size : LET o == Get(t, i) IN o.k = "b" /\ ~o.done}
Init == n = 0 /\ s = [size |-> 0, pages |-> <<>>]
Next == n < 14 /\ n' = n + 1 /\ (\/ s' = Add(s, [k |-> IF n % 3 = 0 THEN "b" ELSE "a", done |-> FALSE, v |-> n])
                                \/ \E i \in 1..s.size : i % 5 = 1 /\ ~Get(s, i).done /\ s' = Set(s, i, [Get(s, i) EXCEPT !.done = TRUE]))
Inv == /\ \A i \in Bad(s) : Get(s, i).k = "b"
       /\ (\E i \in 1..s.size : Get(s, i).k = "b" /\ ~Get(s, i).done) = (Bad(s) # {})
       /\ (\A i \in 1..s.size : Get(s, i).done) = ({i \in 1..s.size : Get(s, i).done} = 1..s.size)
View == Bad(s)
Told == n < 14 \/ Bad(s) # {1, 4, 7}
====
