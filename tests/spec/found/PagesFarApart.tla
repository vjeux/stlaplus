---- MODULE PagesFarApart ----
EXTENDS Integers, Sequences, TLC
\* Numbers near the end of 32 bits.
VARIABLES s, n
Size == 4
Get(h, i) == h.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1]
Set(h, i, x) == [h EXCEPT !.pages[(i - 1) \div Size + 1][((i - 1) % Size) + 1] = x]
Add(h, x) == [size |-> h.size + 1, pages |-> IF h.size % Size = 0 THEN Append(h.pages, <<x>>) ELSE [h.pages EXCEPT ![Len(h.pages)] = Append(@, x)]]
Init == n \in {-2147483647, 2147483647, 1} /\ s = [size |-> 6, pages |-> <<<<1, 2, 3, 4>>, <<5, 6>>>>]
Next == n = 1 /\ n' = -2147483647 - 1 /\ s' = s
Inv == n > 1 \/ n = 1 \/ Get(s, n) = 5
====
