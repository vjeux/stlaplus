---- MODULE KeptFunctions ----
(* TLC keeps a function as it was written if it was applied before anybody needed all of it, and else it lists its values. IsFiniteSet fails for the first kind and says TRUE for the second, and so do some errors.
   Each action is another way to such a function: some of them end with one that is kept, and some with a list. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, f
RECURSIVE Sum(_, _)
Sum(h, i) == IF i = 0 THEN 0 ELSE h[i] + Sum(h, i - 1)
Go == n < 7 /\ n' = n + 1 /\ a' \in 0..2
W1(h) == h[1] > -4 /\ f' = h
W2(h) == Sum(h, 2) = 3 /\ f' = h
W3(h) == (a = 1 \/ h[1] = 1) /\ f' = h
W4(h) == (\A k \in 1..2 : h[k] = k) /\ f' = h
W5(h) == h[1] = 1 /\ f' = [h EXCEPT ![1] = a]
W6(h) == h[1] + a > 0 /\ f' = h
W7(h) == Cardinality({h[i] : i \in 1..2}) = 2 /\ f' = h
W8(h) == (IF a = 2 THEN h[1] = 1 ELSE TRUE) /\ f' = h
W9(h) == h = <<1, 2>> /\ h[1] = 1 /\ f' = h
A1 == Go /\ W1([i \in 1..2 |-> i])
A2 == Go /\ W2([i \in 1..2 |-> i])
A3 == Go /\ W3([i \in 1..2 |-> i])
A4 == Go /\ W4([i \in 1..2 |-> i])
A5 == Go /\ W5([i \in 1..2 |-> i])
A6 == Go /\ W6([i \in 1..2 |-> i])
A7 == Go /\ W7([i \in 1..2 |-> i])
A8 == Go /\ W8([i \in 1..2 |-> i])
A9 == Go /\ W9([i \in 1..2 |-> i])
B1 == Go /\ LET h == [i \in 1..2 |-> i] IN h[1] > -4 /\ f' = h
B2 == Go /\ W1([[i \in 1..2 |-> i] EXCEPT ![2] = a])
Init == n = 0 /\ a = 0 /\ f = <<1, 2>>
Next == A1 \/ A2 \/ A3 \/ A4 \/ A5 \/ A6 \/ A7 \/ A8 \/ A9 \/ B1 \/ B2
Inv == n < 7 \/ a # 1 \/ f[2] # 1 \/ IsFiniteSet(f)
====
