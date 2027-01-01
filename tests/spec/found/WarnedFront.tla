---- MODULE WarnedFront ----
\* A field that isn't there: TLC warns once for each place, and the place is that of what stands in front of EXCEPT. In a small definition that is its argument, and not what stands at the call.
EXTENDS Integers
VARIABLES n, r
None(p) == [p EXCEPT !.c = 1]
Deep(p) == None([p EXCEPT !.d = @])
Twice(p, i) == [[p EXCEPT !.e = i] EXCEPT !.a = @ + 1]
In(p) == [(p) EXCEPT !.f.g = 2]
Init == n = 0 /\ r = [a |-> 1, b |-> 2]
Next == n < 6 /\ n' = n + 1 /\ r' = [a |-> Deep([a |-> n, b |-> 1]).a, b |-> Twice(r, n).a + None(r).b + Twice([a |-> 1, b |-> n], 5).b + In(r).a]
====
