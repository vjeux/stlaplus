---- MODULE CallsInAnInstancea ----
EXTENDS Integers, Sequences
CONSTANT K
VARIABLE v
One(x) == x + K + v
Two(x, y) == LET z == x * K IN z + y + One(x) + One(z)
Three(x, y, z) == [i \in 1..(K % 4) |-> IF x > y THEN One(i) ELSE Two(i, z)]
RECURSIVE Deep(_, _)
Deep(i, s) == IF i = 0 THEN s ELSE Deep(i - 1, s + One(i) * K)
Put(x) == LET t == <<One(x), K, v>> IN [t EXCEPT ![2] = @ + x]
====
