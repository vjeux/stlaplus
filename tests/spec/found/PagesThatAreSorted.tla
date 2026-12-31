---- MODULE PagesThatAreSorted ----
EXTENDS Integers, Sequences, TLC
\* The elements are records and sets that nobody has sorted yet, and a text of one comes out later.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Init == n = 0 /\ s = [size |-> 5, pages |-> <<<<[b |-> 2, a |-> 1], [b |-> 2, a |-> 2], [a |-> 3, b |-> 1], [b |-> 0, a |-> 1]>>, <<[z |-> {3, 1}, b |-> 0, a |-> 9]>>>>]
Next == n < 5 /\ n' = n + 1 /\ s' = Set(s, n + 1, [q |-> 1, b |-> n, a |-> 1])
Inv == /\ {i \in 1..s.size : Get(s, i).a = 1} # {} /\ PrintT(ToString(Get(s, 5))) /\ {i \in 1..s.size : Get(s, i) = [a |-> 1, b |-> 0]} # {9}
       /\ PrintT(ToString(s))
====
