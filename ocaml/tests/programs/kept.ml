(* What nobody uses still has to happen: calls, exceptions, assignments and tests whose value is thrown away. Each line shows what
   was done, in which order, and how it ended. *)

[@@@warning "-a"]

let say s = print_string s; print_char ' '
let hit n = say (string_of_int n); n
let zero = int_of_string "0"
let yes = int_of_string "1" = 1
let no = not yes

let test name f =
  Printf.printf "%s: " name;
  match f () with
  | () -> print_endline "."
  | exception Unix.Unix_error (e, f, a) -> Printf.printf "Unix_error %s %s %s\n" (Unix.error_message e) f a
  | exception e -> print_endline (Printexc.to_string e)

(* The same thing thrown away in different ways: [f] can raise, or do something. *)
let all name (f : unit -> 'a) =
  test (name ^ " ignore") (fun () -> ignore (f ()));
  test (name ^ " let _") (fun () -> let _ = f () in ());
  test (name ^ " let x") (fun () -> let x = f () in ());
  test (name ^ " ;") (fun () -> f (); ());
  test (name ^ " argument") (fun () -> (fun _ -> ()) (f ()));
  test (name ^ " caught") (fun () -> try ignore (f ()); say "through" with e -> say "caught");
  test (name ^ " match") (fun () -> match f () with exception Not_found -> say "not found" | _ -> say "value");
  test (name ^ " pair") (fun () -> let _ = f (), hit 7 in ());
  test (name ^ " or") (fun () -> let _ = no || (ignore (f ()); true) in ())

type r = { a : int; mutable b : int; c : string }
type t = A | B of int | C of int * int
exception Mine of int

let arr = [| 1; 2; 3 |]
let floats = [| 1.; 2. |]
let rows = [| [| 1 |]; [| 2; 3 |] |]
let table : (int, string) Hashtbl.t = Hashtbl.create 3
let f1 = fun x -> x + zero
let f2 = fun x -> x - zero
let five = hit 5
let some : int option = if yes then None else Some 1
let list = if yes then [ 1; 2 ] else []
let r0 = { a = 1; b = 2; c = "c" }

(* Exceptions of the language, written where they are thrown away: then the translator sees the operation itself. *)
let language () =
  test "div ignore" (fun () -> ignore (1 / zero));
  test "div let _" (fun () -> let _ = 1 / zero in ());
  test "div let x" (fun () -> let x = 1 / zero in ());
  test "div ;" (fun () -> 1 / zero; ());
  test "mod" (fun () -> ignore (five mod zero));
  test "mod x" (fun () -> let x = five mod zero in ());
  test "div in sum" (fun () -> ignore (1 + (2 * (3 / zero))));
  test "div compared" (fun () -> ignore (3 / zero = 1));
  test "div in float" (fun () -> ignore (float_of_int (3 / zero)));
  test "div32" (fun () -> ignore (Int32.div 1l (Int32.of_int zero)));
  test "rem64" (fun () -> let _ = Int64.rem 1L (Int64.of_int zero) in ());
  test "divnative" (fun () -> let x = Nativeint.div 1n (Nativeint.of_int zero) in ());
  test "array" (fun () -> ignore arr.(five));
  test "array let _" (fun () -> let _ = arr.(five) in ());
  test "array let x" (fun () -> let x = arr.(-1) in ());
  test "array ;" (fun () -> arr.(five); ());
  test "array of floats" (fun () -> let x = floats.(five) in ());
  test "row" (fun () -> let x = rows.(0).(1) in ());
  test "row 2" (fun () -> let x = rows.(five).(hit 0) in ());
  test "set" (fun () -> arr.(five) <- hit 3);
  test "set float" (fun () -> floats.(five) <- 3.);
  test "float array" (fun () -> let x = Float.Array.get (Float.Array.make 2 0.) five in ());
  test "string" (fun () -> let x = "abc".[five] in ());
  test "string ignore" (fun () -> ignore "abc".[five]);
  test "bytes" (fun () -> let x = Bytes.get (Bytes.make 2 'a') five in ());
  test "bytes set" (fun () -> Bytes.set (Bytes.make 2 'a') five 'b');
  test "int32 in string" (fun () -> let x = String.get_int32_le "abc" zero in ());
  test "int16 in string" (fun () -> let _ = String.get_uint16_be "a" zero in ());
  test "compare functions" (fun () -> ignore (f1 = f2));
  test "compare functions 2" (fun () -> let _ = compare f1 f2 in ());
  test "compare functions 3" (fun () -> let x = max (f1, 1) (f2, 2) in ());
  test "less" (fun () -> let x = f1 < f2 in ());
  test "polymorphic, no exception" (fun () -> let x = (1, "a") = (1, "b") in say "ok");
  test "assert false" (fun () -> assert false);
  test "assert" (fun () -> assert (five < 3));
  test "assert true" (fun () -> assert (hit 3 = 3));
  test "assert unused" (fun () -> let x = assert (five < 3) in ());
  test "one of a list" (fun () -> let [ x ] = list in ());
  test "some" (fun () -> let (Some y) = some in ());
  test "some _" (fun () -> let (Some _) = some in ());
  test "constant 1" (fun () -> let (1, z) = five, 2 in ());
  test "record" (fun () -> let { a = 3; _ } = r0 in ());
  test "char" (fun () -> let 'x' = "abc".[0] in ());
  test "text" (fun () -> let "x" = r0.c in ());
  test "constructor" (fun () -> let (B _) = (if yes then A else B 1) in ());
  test "lazy" (fun () -> let (lazy x) = lazy (failwith "forced") in ());
  test "array pattern" (fun () -> let [| x; y |] = arr in ());
  test "match" (fun () -> match five with 1 -> () | 2 -> say "two");
  test "match unused" (fun () -> ignore (match five with 1 -> 2 | 2 -> 3));
  test "match in let" (fun () -> let x = match list with [] -> 1 | [ _ ] -> 2 in ());
  test "function" (fun () -> ignore ((function 1 -> 2 | 3 -> 4) five));
  test "function let" (fun () -> let x = (function A -> 1 | C _ -> 2) (B five) in ());
  test "guard" (fun () -> match five with n when hit n = 3 -> () | n when hit (n + 1) = 6 -> say "six");
  test "guard fails" (fun () -> match five with n when hit n = 3 -> ());
  test "guard raises" (fun () -> match five with n when failwith "guard" -> () | _ -> ());
  test "all is well" (fun () -> let [ x; y ] = list in let { b; _ } = r0 in let (Some _ | None) = Some 1 in say "ok")

(* Functions of the library, thrown away where they are called. *)
let library () =
  test "failwith" (fun () -> ignore (failwith "a"));
  test "failwith _" (fun () -> let _ = failwith "a" in ());
  test "invalid_arg" (fun () -> let x = invalid_arg "b" in ());
  test "raise" (fun () -> let x = raise (Mine (hit 4)) in ());
  test "raise ;" (fun () -> raise Exit; ());
  test "raise_notrace" (fun () -> ignore (raise_notrace Not_found));
  test "or failwith" (fun () -> let _ = no || failwith "check" in ());
  test "and failwith" (fun () -> let _ = yes && failwith "check" in ());
  test "or ignore" (fun () -> ignore (hit 1 = 2 || failwith "check"));
  test "or not needed" (fun () -> ignore (hit 1 = 1 || failwith "check"));
  test "if not" (fun () -> if not (hit 1 = 2) then failwith "not");
  test "if unused" (fun () -> let x = if no then 1 else failwith "else" in ());
  test "if constant" (fun () -> if false then failwith "never" else say "else");
  test "hd" (fun () -> ignore (List.hd []));
  test "nth" (fun () -> let x = List.nth list five in ());
  test "find" (fun () -> let _ = List.find (fun x -> hit x > 9) list in ());
  test "assoc" (fun () -> ignore (List.assoc 1 []));
  test "table" (fun () -> let x = Hashtbl.find table 1 in ());
  test "option" (fun () -> ignore (Option.get some));
  test "int_of_string" (fun () -> let x = int_of_string "x" in ());
  test "float_of_string" (fun () -> let x = float_of_string "x" in ());
  test "bool_of_string" (fun () -> ignore (bool_of_string "x"));
  test "int32 of string" (fun () -> let x = Int32.of_string "zz" in ());
  test "sub" (fun () -> let x = String.sub "abc" 2 five in ());
  test "make" (fun () -> let x = Array.make (-1) 0 in ());
  test "make bytes" (fun () -> let x = Bytes.create (-1) in ());
  test "chr" (fun () -> let x = Char.chr 300 in ());
  test "blit" (fun () -> Array.blit arr 0 arr 2 five);
  test "index" (fun () -> let x = String.index "abc" 'x' in ());
  test "map2" (fun () -> let x = List.map2 (fun a b -> hit (a + b)) [ 1; 2 ] [ 3 ] in ());
  test "getenv" (fun () -> let x = Sys.getenv "NO_SUCH_VARIABLE" in ());
  test "open" (fun () -> let x = open_in "/no/such/file" in ());
  test "readdir" (fun () -> ignore (Sys.readdir "/no/such/directory"));
  test "remove" (fun () -> Sys.remove "/no/such/file");
  test "stat" (fun () -> let x = Unix.stat "/no/such/file" in ());
  test "Str" (fun () -> ignore (Str.search_forward (Str.regexp "x") "abc" 0));
  test "Str group" (fun () -> ignore (Str.string_match (Str.regexp "a") "abc" 0); let x = Str.matched_group 3 "abc" in ());
  test "scanf" (fun () -> Scanf.sscanf "a" "%d" (fun x -> ()));
  test "sprintf" (fun () -> ignore (Printf.sprintf "%d%d" (hit 1) (hit 2)));
  test "stack" (fun () -> let x = Stack.pop (Stack.create ()) in ());
  test "queue" (fun () -> ignore (Queue.take (Queue.create () : int Queue.t)));
  test "buffer" (fun () -> let x = Buffer.nth (Buffer.create 3) 3 in ());
  test "seq" (fun () -> let x = List.of_seq (Seq.map hit (List.to_seq list)) in ());
  test "format" (fun () -> let x = Format.asprintf "%a" (fun f x -> Format.fprintf f "%d" (hit x)) 8 in ())

(* What is computed and thrown away, and what is not computed. *)
let values () =
  test "call" (fun () -> ignore (hit 1));
  test "sum" (fun () -> ignore (hit 1 + hit 2));
  test "tuple" (fun () -> ignore (hit 1, hit 2, hit 3));
  test "tuple raises" (fun () -> ignore ((failwith "a" : int), (failwith "b" : int)));
  test "list" (fun () -> ignore [ hit 1; hit 2 ]);
  test "array" (fun () -> ignore [| hit 1; hit 2 |]);
  test "constructor" (fun () -> ignore (C (hit 1, hit 2)));
  test "record" (fun () -> ignore { a = hit 1; b = hit 2; c = (say "c"; "c") });
  test "record with" (fun () -> ignore { (say "old"; r0) with a = hit 1 });
  test "record with all" (fun () -> ignore { (say "old"; r0) with a = hit 1; b = hit 2; c = "" });
  test "fst" (fun () -> ignore (fst (1, hit 2)));
  test "snd raises" (fun () -> ignore (snd ((failwith "a" : int), 1)));
  test "not" (fun () -> ignore (not (hit 1 = 1)));
  test "function, not called" (fun () -> ignore (fun () -> hit 1));
  test "lazy, not forced" (fun () -> ignore (lazy (hit 1)));
  test "lazy forced" (fun () -> ignore (Lazy.force (lazy (hit 1))));
  test "ref" (fun () -> let x = ref (hit 1) in ());
  test "assigned, never read" (fun () -> let x = ref 0 in x := hit 2);
  test "assigned, raises" (fun () -> let x = ref 0 in x := 1 / zero; ());
  test "assigned twice" (fun () -> let x = ref 0 in x := hit 1; x := hit 2);
  test "incr" (fun () -> incr (ref (hit 1)));
  test "field" (fun () -> ignore (r0.b <- hit 3); say (string_of_int r0.b));
  test "field read" (fun () -> ignore (say "r"; r0).b);
  test "|>" (fun () -> hit 1 |> succ |> ignore);
  test "@@" (fun () -> ignore @@ succ @@ hit 1);
  test "opaque" (fun () -> ignore (Sys.opaque_identity (hit 1)));
  test "magic" (fun () -> ignore (Obj.magic (hit 1)));
  test "pair in let" (fun () -> let a, b = hit 1, hit 2 in ());
  test "pair in let, one used" (fun () -> let a, b = hit 1, hit 2 in ignore a);
  test "pair of if" (fun () -> let a, b = if yes then hit 1, hit 2 else hit 3, hit 4 in ());
  test "match on pair" (fun () -> match hit 1, hit 2 with _ -> ());
  test "match on pair, raises" (fun () -> match hit 1, failwith "second" with _ -> ());
  test "match on pair, variable" (fun () -> match hit 1, hit 2 with p -> ignore p);
  test "match on pair, both" (fun () -> match hit 1, hit 2 with a, b -> ());
  test "match on pair, alias" (fun () -> match hit 1, hit 2 with ((a, _) as p) -> ignore p | p -> ());
  test "match on pair, or" (fun () -> match hit 1, hit 2 with (1, _ | _, 1) -> say "one" | p -> ());
  test "match on pair, exception" (fun () -> match hit 1, hit 2 with exception Not_found -> () | p -> ());
  test "match on pair, exception 2" (fun () -> match hit 1, hit 2 with exception Not_found -> () | 3, _ -> () | _, b -> ignore (hit b));
  test "match on pair, exception raised" (fun () -> match hit 1, failwith "second" with exception Failure s -> say s | _ -> ());
  test "match on pair of units" (fun () -> match say "a", say "b" with _ -> ());
  test "match on pair of units 2" (fun () -> match say "a", say "b" with (), () -> ());
  test "match on pair of floats" (fun () -> match float_of_int (hit 1), float_of_int (hit 2) with p -> print_float (fst p +. snd p));
  test "match on three" (fun () -> match hit 1, (hit 2, hit 3), hit 4 with x -> ignore x);
  test "let pair" (fun () -> let p = hit 1, hit 2 in ignore p);
  test "function on pair" (fun () -> (function 1, _ -> say "one" | _ -> ()) (hit 1, hit 2));
  test "arguments" (fun () -> (fun a b c -> ()) (hit 1) (hit 2) (hit 3));
  test "arguments of a known function" (fun () -> ignore (min (hit 1) (hit 2)));
  test "operators" (fun () -> ignore (hit 1 + hit 2 * hit 3 - hit 4));
  test "comparison" (fun () -> ignore (compare (hit 1) (hit 2)); ignore (hit 3 < hit 4); ignore ("a" ^ string_of_int (hit 5) = "b" ^ string_of_int (hit 6)));
  test "array get" (fun () -> ignore (say "a"; arr).(hit 1));
  test "array set" (fun () -> (say "a"; arr).(hit 1) <- hit 2);
  test "string get" (fun () -> ignore (say "a"; "abc").[hit 1]);
  test "bytes set" (fun () -> Bytes.set (say "a"; Bytes.make 3 'x') (hit 1) (say "c"; 'c'));
  test "field set" (fun () -> (say "r"; r0).b <- hit 5);
  test "ref set" (fun () -> (say "r"; ref 0) := hit 5);
  test "cons" (fun () -> ignore (hit 1 :: hit 2 :: (say "l"; [])));
  test "function computed" (fun () -> (say "f"; fun x y -> ()) (hit 1) (hit 2));
  test "function from an if" (fun () -> ignore ((if hit 1 = 1 then succ else pred) (hit 2)));
  test "function from a match" (fun () -> ignore ((match hit 1 with 1 -> succ | _ -> pred) (hit 2)));
  test "function from a list" (fun () -> ignore ((List.hd [ (ignore (hit 1); succ) ]) (hit 2)));
  test "function from a try" (fun () -> ignore ((try ignore (hit 1); succ with Not_found -> pred) (hit 2)));
  test "function from a let" (fun () -> ignore ((let x = hit 1 in fun y -> hit (x + y)) (hit 2)));
  test "function from a reference" (fun () -> let r = ref succ in ignore (!r (r := (fun x -> hit (x + 10)); hit 2)));
  test "function that raises" (fun () -> ignore ((raise (Mine (hit 1))) (hit 2)));
  test "function that raises, two arguments" (fun () -> ignore ((raise (Mine (hit 1))) (hit 2) (hit 3)));
  test "function after an assert" (fun () -> ignore ((assert (hit 1 = 2); succ) (hit 2)));
  test "function from a call" (fun () -> let f a = ignore (hit a); fun b c -> ignore (hit (a + b + c)) in (f (hit 1)) (hit 2) (hit 3); f (hit 4) (hit 5) (hit 6));
  test "function from a field" (fun () -> ignore ((snd (hit 1, succ)) (hit 2)));
  test "functions with two arguments" (fun () -> ignore ((if hit 1 = 1 then ( + ) else ( - )) (hit 2) (hit 3)));
  test "units as arguments" (fun () -> (fun () () -> say "body") (say "a") (say "b"));
  test "units and numbers" (fun () -> (fun () a () b -> say "body") (say "a") (hit 1) (say "b") (hit 2));
  test "unit raises" (fun () -> (fun () a -> say "body") (failwith "unit") (hit 1));
  test "unit raises 2" (fun () -> (fun a () -> say "body") (failwith "number") (say "b"));
  test "unit to a function" (fun () -> let f () x () = ignore (hit x) in f (say "a") (hit 1) (say "c"); List.iter (f (say "d") (hit 2)) [ () ]);
  test "match _" (fun () -> match hit 1 with _ -> ());
  test "unit argument" (fun () -> (fun () -> say "body") (say "argument"));
  test "partial" (fun () -> ignore ((fun a b -> hit (a + b)) (hit 1)));
  test "partial of library" (fun () -> ignore (List.map (say "f"; hit)));
  test "many" (fun () -> ignore (List.map hit [ 1; 2; 3 ]); List.iter (fun x -> ignore (hit x)) [ 4; 5 ]);
  test "init" (fun () -> let x = Array.init 3 hit in ());
  test "concat" (fun () -> ignore ((say "a"; "a") ^ (say "b"; "b")));
  test "append" (fun () -> ignore ([ hit 1 ] @ [ hit 2 ]));
  test "string of" (fun () -> ignore (string_of_int (hit 1)));
  test "sequence" (fun () -> hit 1; hit 2; ());
  test "let in let" (fun () -> let x = let y = hit 1 in hit 2 in ());
  test "true || " (fun () -> let _ = hit 1 = 1 || hit 2 = 2 in ());
  test "true && " (fun () -> let _ = hit 1 = 1 && hit 2 = 2 in ());
  test "false && " (fun () -> let _ = hit 1 = 2 && hit 2 = 2 in ())

(* Loops, recursion, handlers. *)
(* Functions that end with a call of each other: the arguments of such a call have an order too, also those of type unit. *)
let rec ping (_ : unit) n (_ : unit) = if n <= 0 then say "end" else pong (say "p1") (hit (n - 1)) (say "p2")
and pong (_ : unit) n (_ : unit) = if n <= 0 then say "end" else ping (say "q1") (hit (n - 1)) (say "q2")

let rec same (keep : int) (_ : unit) n = if n <= 0 then say (string_of_int keep) else same keep (say "s") (hit (n - 1))

(* A literal on either side of a comparison, also when the other side is a constant as well. *)
let literals () =
  let t = "t" and yes = true and no = false in
  let show l = say (String.concat " " (List.map string_of_bool l)) in
  test "literals" (fun () -> show [ "a" = t; t = "a"; "t" = t; t = "t"; "a" <> t; t <> "a"; "a" = "a"; "a" = "b"; "a" <> "b" ]);
  test "literals that say something" (fun () -> show [ "a" = (say "right"; "a"); (say "left"; "a") = "a"; "b" <> (say "right"; "a"); (say "left"; "a") <> "b" ]);
  test "truth" (fun () -> show [ true = yes; no = true; yes = false; false = no; yes <> true; false <> no; (say "x"; true) = false; true = (say "y"; true); (say "z"; false) <> false ]);
  test "literals that raise" (fun () -> show [ "a" = failwith "no" ]);
  test "literals that raise, left" (fun () -> show [ failwith "no" = "a" ]);
  test "matched literals" (fun () -> say (match t with "a" -> "a" | "t" -> "t" | _ -> "other"); say (match "t" with "a" -> "a" | s when s = t -> "same" | _ -> "other"))

let circles () =
  test "circle" (fun () -> ping () 3 ());
  test "itself" (fun () -> same 7 () 3)

let control () =
  test "for" (fun () -> for _ = hit 1 to hit 3 do say "x" done);
  test "for, never" (fun () -> for i = hit 3 to hit 1 do say "x" done);
  test "for, raises" (fun () -> for i = 1 to 1 / zero do () done);
  test "while" (fun () -> let n = ref 3 in while decr n; !n > 0 do say "x" done);
  test "while raises" (fun () -> while failwith "condition" do () done);
  test "endless" (fun () -> let n = ref 0 in ignore (while true do incr n; if !n = 100000 then raise Exit done));
  test "recursion" (fun () -> let rec go n = if n = 0 then raise Exit else go (n - 1) in ignore (go 100000));
  test "recursion let" (fun () -> let rec go n = if n = 0 then failwith "end" else 1 + go (n - 1) in let x = go 1000 in ());
  test "handler, value unused" (fun () -> ignore (try failwith "x" with Failure _ -> hit 2));
  test "handler for division" (fun () -> try ignore (1 / zero); say "no" with Division_by_zero -> say "caught");
  test "handler for index" (fun () -> try let _ = arr.(9) in say "no" with Invalid_argument s -> say s);
  test "handler for search" (fun () -> try ignore (List.find (fun _ -> false) list); say "no" with Not_found -> say "caught");
  test "handler for match" (fun () -> try ignore (match five with 1 -> 1); say "no" with Match_failure (f, l, c) -> Printf.printf "%s %d %d " f l c);
  test "handler for assert" (fun () -> try assert (five = 1); say "no" with Assert_failure (f, l, c) -> Printf.printf "%s %d %d " f l c);
  test "handler for pattern" (fun () -> try let [ x ] = list in say "no" with Match_failure _ -> say "caught");
  test "handler, wrong one" (fun () -> try ignore (1 / zero) with Not_found -> say "caught");
  test "handler again" (fun () -> try try ignore (1 / zero) with e -> say "inner"; raise e with Division_by_zero -> say "outer");
  test "handler raises" (fun () -> try ignore (failwith "a") with Failure _ -> ignore (failwith "b"));
  test "match with exception" (fun () -> match 1 / zero with exception Division_by_zero -> say "caught" | _ -> say "no");
  test "protect" (fun () -> Fun.protect ~finally:(fun () -> say "finally") (fun () -> ignore (failwith "body")));
  test "local exception" (fun () -> let exception Local in let _ = raise Local in ());
  test "optional" (fun () -> let f ?(x = failwith "default") () = () in f ());
  test "optional given" (fun () -> let f ?(x = failwith "default") () = () in f ~x:(hit 1) ());
  test "labels" (fun () -> let f ~a ~b = () in f ~b:(hit 1) ~a:(hit 2));
  test "nested function" (fun () -> let f () = failwith "inner" in let x = f () in ())

module type S = sig val x : int end
class c n = object
  val v = hit n
  method m k = hit k
  method two a b = hit (a + b)
  method bad : int = failwith "method"
end

(* Modules, objects and effects. *)
let modules () =
  test "local module" (fun () -> let module M = struct let () = say "body" let x = hit 1 end in ());
  test "functor" (fun () -> let module F (X : S) = struct let y = hit (X.x + 1) end in let module M = F (struct let x = hit 1 end) in ());
  test "local module raises" (fun () -> let module M = struct let x = 1 / zero end in ());
  test "open" (fun () -> let open struct let x = hit 1 end in ());
  test "first class" (fun () -> let (module M : S) = (say "pack"; (module struct let x = hit 1 end : S)) in ());
  test "new" (fun () -> let _ = new c (hit 2) in ());
  test "method after its object" (fun () -> let o () = say "o"; new c 7 in ignore ((o ())#m (hit 3)); ignore ((o ())#two (hit 1) (hit 2)));
  test "method" (fun () -> let o = new c 1 in ignore (o#m (hit 3)); let x = o#bad in ());
  test "object" (fun () -> ignore (object val v = hit 1 end));
  test "effect" (fun () ->
      let open Effect.Deep in
      let module E = struct type _ Effect.t += Ask : int Effect.t end in
      try_with (fun () -> ignore (Effect.perform E.Ask); let x = Effect.perform E.Ask in say "end") ()
        { effc = fun (type a) (e : a Effect.t) -> match e with E.Ask -> Some (fun (k : (a, _) continuation) -> say "ask"; continue k 1) | _ -> None })

(* The names of exceptions depend on the module that they are in. *)
module Named = struct
  exception Inside
  module Deep = struct exception Inside end
  module Make (X : S) = struct exception In_functor of int module Deep = struct exception In_functor end end
  module Unit () = struct exception In_functor end
  module Two (X : S) (Y : S) = struct exception In_functor end
  include struct exception Included end
  open struct exception Opened end
  let opened = Opened
end
module One = struct let x = 1 end
module Made = Named.Make (One)
module Unit = Named.Unit ()
module Two = Named.Two (One) (One)
module type E = sig exception Packed end
type exn += Extended | Extended_too of string

let names () =
  let local () = let exception Local of int in Local 3 in
  let in_module () = let module M = struct exception In_module module N = struct exception In_module end end in [ M.In_module; M.N.In_module ] in
  let packed () = let module M = (val (module struct exception Packed end : E)) in M.Packed in
  let opened () = let open struct exception Local_open end in Local_open in
  List.iter
    (fun e -> test "name" (fun () -> raise e))
    ([ Mine 1; Named.Inside; Named.Deep.Inside; Made.In_functor 2; Made.Deep.In_functor; Unit.In_functor; Two.In_functor; Named.Included; Named.opened;
       Extended; Extended_too "x"; local (); packed (); opened (); Scanf.Scan_failure "s"; Arg.Bad "b"; Arg.Help "h"; Stack.Empty; Queue.Empty; Parsing.Parse_error;
       Fun.Finally_raised Exit; Unix.Unix_error (Unix.EPERM, "f", "a"); Sys.Break; Lazy.Undefined; Exit; End_of_file; Out_of_memory; Stack_overflow;
       Match_failure ("f", 1, 2); Assert_failure ("f", 1, 2); Undefined_recursive_module ("f", 1, 2); Effect.Continuation_already_resumed ]
    @ in_module ())

(* At the top of a file. *)
let _ = hit 101
let (_ : int) = hit 102
let unused = hit 103
let _, unused2 = hit 104, hit 105
let () = ignore (hit 106)
module Unused = struct let x = hit 107 let () = say "Unused" end
module F () = struct let () = say "F" let y = hit 108 end
module Never () = struct let () = say "never" end
module Applied = F ()
include (struct let () = say "included" let z = hit 109 end)
let rec unused_f x = failwith "never called"
let unused3 = try 1 / zero with Division_by_zero -> hit 110;;
hit 111;;
print_newline ();;

let () =
  all "a value" (fun () -> 1);
  all "something printed" (fun () -> hit 3);
  all "Failure" (fun () -> failwith "f");
  all "Not_found" (fun () -> raise Not_found);
  all "Division_by_zero" (fun () -> 1 / zero);
  all "index" (fun () -> arr.(five));
  language ();
  library ();
  values ();
  control ();
  circles ();
  literals ();
  modules ();
  names ();
  let file = Filename.temp_file "kept" ".txt" in
  Out_channel.with_open_bin file (fun oc -> output_string oc "abc\ndef\n");
  let ic = open_in file in
  ignore (input_char ic);
  ignore (really_input_string ic 1);
  Printf.printf "at %d after two characters were read and thrown away\n" (pos_in ic);
  seek_in ic (in_channel_length ic);
  test "end of file" (fun () -> let x = input_char ic in ());
  test "end of file, line" (fun () -> ignore (input_line ic));
  close_in ic;
  Sys.remove file;
  test "closed" (fun () -> let x = input_char ic in ());
  test "exit" (fun () -> at_exit (fun () -> say "at exit"); let x = exit 3 in ())
