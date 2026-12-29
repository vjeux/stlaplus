---- MODULE TheoremsAndShared ----
\* The definition or the theorem asks for v, then for w, and for v again. What stands in place of w asks for z inside of ENABLED, and there z gets another value and forgets the one that it had. But v has it: it is a name of its own, which nobody asks for in there.
EXTENDS Integers, TLC
VARIABLES x, y, out
Say(n, e) == IF PrintT(<<n, e>>) THEN e ELSE 0
Plain(p, q) == p + q + p
Old(q) == IF ENABLED (x' = 1 /\ y' = 0 /\ out' = q) THEN 1 ELSE 2
I(p, q) == INSTANCE TheoremsAndSharedIn WITH v <- p, w <- q
W(p) == INSTANCE TheoremsAndSharedIn WITH v <- p, w <- (IF ENABLED (x' = 1 /\ y' = 0 /\ out' = p) THEN 1 ELSE 2)
D(a) == LET z == Say("D", a) IN W(z)!Sum
E(a) == LET z == Say("E", a) IN W(z)!Add
F(a) == LET z == Say("F", a + x) IN Plain(z, z')
G(a) == LET z == Say("G", a) IN I(z, Old(z))!Sum
H(a) == LET z == Say("H", a) IN I(z, Old(z))!Long(1)
K(a) == IF a > 50 THEN FALSE ELSE LET z == Say("K", a) IN I(z, Old(z))!Sum /\ I(z, a)!Sum /\ W(z)!Sum /\ z >= 0
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + x) % 3 /\ out' = <<D(x), E(x), F(x), G(x), H(x), K(x)>>
====
