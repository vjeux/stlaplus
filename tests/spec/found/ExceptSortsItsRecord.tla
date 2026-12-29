---- MODULE ExceptSortsItsRecord ----
\* A new value compares the record that it goes into, and that sorts it. TLC copies the record afterwards, so the new one is sorted, too, and its text shows it. A second part, or one that compares nothing, changes no order.
EXTENDS Naturals, TLC
VARIABLES n, t
First == [za |-> 0, zb |-> 0]
One(x) == LET r == [zb |-> x, za |-> 2] IN ToString([r EXCEPT !.zb = IF r = [za |-> 2, zb |-> x] THEN 5 ELSE 6])
Two(x) == LET r == [zb |-> x, za |-> 2] IN ToString([r EXCEPT !.zb = 5, !.za = IF r = First THEN 7 ELSE 8])
Both(x) == LET r == [zb |-> x, za |-> 2] IN ToString([r EXCEPT !.zb = IF r = First THEN 5 ELSE @ + 6, !.zb = @ + 1, !.za = @ + 1])
Kept(x) == LET r == [zb |-> x, za |-> 2] IN ToString(<<[r EXCEPT !.zb = 5], r>>)
Init == n = 0 /\ t = <<>>
Next == n < 2 /\ n' = n + 1 /\ t' = <<One(n), Two(n), Both(n), Kept(n)>>
Inv == n < 2
====
