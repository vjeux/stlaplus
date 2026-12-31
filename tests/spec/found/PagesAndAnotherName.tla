---- MODULE PagesAndAnotherName ----
EXTENDS Integers, Sequences, TLC
\* The condition needs something else from outside: a variable, an argument, the number itself, another list. Then the same element can have another answer.
VARIABLES s, t, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
A(k) == {i \in 1..s.size : Get(s, i) > k}
B == {i \in 1..s.size : Get(s, i) > n}
C == {i \in 1..s.size : Get(s, i) > i}
D == {i \in 1..s.size : Get(s, i) > Get(t, i)}
F == {i \in 1..s.size : LET k == Get(s, i) IN k > 2 /\ k < 5}
G(h) == {i \in 1..h.size : Get(h, i) > 2}
Init == n = 0 /\ s = [size |-> 6, pages |-> <<<<1, 2, 3, 4>>, <<5, 6>>>>] /\ t = s
Next == n < 5 /\ n' = n + 1 /\ s' = s /\ t' = Set(t, n + 1, 0)
Inv == Print(<<A(n), B, C, D, F, G(s), G(t), A(3)>>, TRUE)
====
