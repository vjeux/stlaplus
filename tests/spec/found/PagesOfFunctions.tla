---- MODULE PagesOfFunctions ----
EXTENDS Integers, Sequences, TLC
\* The pages are functions on 1..4 and no sequences, and one of them is a function that TLC keeps as it was written.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
F(k) == [j \in 1..4 |-> 10 * k + j]
Init == n = 1 /\ s \in {[size |-> 8, pages |-> [k \in 1..2 |-> F(k)]], [size |-> 8, pages |-> <<F(1), [j \in {1, 2, 3, 4} |-> j]>>], [size |-> 8, pages |-> <<[j \in 1..3 |-> <<j>>], F(2)>>]}
Next == n < 9 /\ n' = n + 1 /\ s' = s
Inv == n > 8 \/ n = 4 \/ Get(s, n) # 22
All == {i \in 1..3 : Get(s, i) = 13} \in {{}, {3}}
====
