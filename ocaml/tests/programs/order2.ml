[@@@warning "-8"]
(* The order in which the parts of all kinds of expressions are evaluated: each part prints its number. *)

let say n = print_int n; print_char ' '; n
let line n = print_string (n ^ "\n")
let sayf n f = ignore (say n); f
let ( let* ) x f = ignore (say 90); f x
let ( and* ) a b = ignore (say 91); (a, b)
let ( +! ) a b = ignore (say 92); a + b
let show = function Failure s -> print_string s | Invalid_argument s -> print_string s | Not_found -> print_string "Not_found" | _ -> print_string "other"
let opaque = Sys.opaque_identity
type r = { mutable a : int; mutable b : int; mutable f : float }
class c x = object (self) val mutable u = say (x + 1) val mutable v = say (x + 2) method get = u * 10 + v method set y = u <- say y; v <- u + say 7 method both a b = ignore (say a); self#get + b end
class e = object (self) val mutable u = say 21 method get = u method twice = self#get + self#get end
class d = object inherit e as super val w = say 30 method! get = super#get + w end
let def ?(a = say 1) ?(b = say 2) () = a + b
let def2 ?(a = say 1) ?(b = a + say 2) c = a + b + c
let lab ~a ~b ~c = a * 100 + b * 10 + c
let lazies (lazy a) (lazy b) = a + b
let lazies2 (lazy a) ?(d = say 8) (lazy b) = a + b + d
let three a b = ignore (say 50); fun c -> a + b + c
let () =
  ignore (say 1 |> sayf 2 (fun x -> x)); line "|> with an effect in the function";
  ignore (sayf 2 (fun x -> x) @@ say 1); line "@@ with an effect in the function";
  ignore ((fun x -> x) @@ say 1 + say 2); line "@@ with a sum";
  ignore (say 1 |> ( + ) (say 2)); line "|> with a part of a sum";
  ignore (say 1 |> three (say 2) |> fun f -> f (say 3)); line "|> with too few arguments";
  ignore (three (say 1) (say 2) (say 3)); line "too many arguments";
  ignore (lab ~c:(say 3) ~a:(say 1) ~b:(say 2)); line "labels in another order";
  ignore ((lab ~c:(say 3)) ~b:(say 2) ~a:(say 1)); line "labels in two steps";
  (let g = lab ~b:(say 2) in line "a label later: waits"; ignore (g ~a:(say 1) ~c:(say 3))); line "a label later";
  ignore (def ()); line "both defaults"; ignore (def ~b:(say 5) ()); line "one default"; ignore (def ~b:(say 5) ~a:(say 6) ()); line "no default";
  ignore (def ?a:(ignore (say 3); None) ?b:(ignore (say 4); Some (say 5)) ()); line "options given";
  ignore (def2 (say 9)); line "a default that uses the other one"; (let g = def2 ~b:(say 4) in ignore (g (say 5))); line "a default in two steps";
  ignore (lazies (lazy (say 1)) (lazy (say 2))); line "lazy parameters"; ignore (lazies2 (lazy (say 1)) (lazy (say 2))); line "lazy parameters around a default";
  (let g = lazies (lazy (say 1)) in line "one lazy parameter: waits"; ignore (g (lazy (say 2)))); line "the other lazy parameter"

let () =
  let a = [| 1; 2; 3 |] and s = Bytes.of_string "abc" and f = [| 1.; 2. |] in
  a.(say 1) <- say 2; line "an array is set"; (ignore (say 3); a).(say 1) <- say 2; line "an array from an expression is set";
  Bytes.set (ignore (say 3); s) (say 1) (Char.chr (say 97)); line "bytes are set"; f.(say 0) <- float_of_int (say 5); line "a float is set";
  (try a.(ignore (say 1); opaque 7) <- (ignore (say 2); failwith "value") with e -> show e); line "outside, and the value fails";
  (try a.(ignore (say 1); failwith "index") <- (ignore (say 2); 3) with e -> show e); line "the index fails";
  (try ignore ((ignore (say 1); failwith "array" : int array).(ignore (say 2); opaque 9)) with e -> show e); line "the array fails";
  ignore (a.(say 1) + a.(say 2)); line "two parts of an array"; ignore (a.(a.(ignore (say 0); 0) + say 1)); line "a part inside of a part";
  let r = { a = say 1; b = say 2; f = float_of_int (say 3) } in line "a record";
  (ignore (say 3); r).a <- say 4; line "a field is set"; r.f <- float_of_int (say 5) +. r.f; line "a float field is set";
  let r2 = { r with b = say 6; a = say 7 } in line "a record from another"; ignore r2;
  let x = ref 1 in (ignore (say 1); x) := say 2; line "a reference is set"; x := !x + (x := 10; say 3); print_int !x; line " a reference is read and set"

let () =
  ignore (let* x = say 1 in x + say 2); line "let*"; ignore (let* x = say 1 and* y = say 2 in x + y + say 3); line "let* and*";
  ignore (let* x = say 1 and* y = say 2 and* z = say 4 in ignore x; ignore y; ignore z; say 3); line "let* and* and*"; ignore (say 1 +! say 2 +! say 3); line "an operator of our own";
  (let o = new c (say 1) in line "an object"; print_int o#get; o#set (say 5); print_int o#get; line " a method"; ignore ((ignore (say 1); o)#both (say 2) (say 3)); line "a method with two arguments");
  (let o = new d in line "an object that inherits"; print_int o#get; print_int o#twice; line " its method");
  (let o = object val a = say 1 val b = say 2 method s = a + b end in line "an object of its own"; print_int o#s; line "");
  ignore (say 1 = 1 && say 2 = 3 || say 4 = 4 && say 5 = 5); line "and, or"; ignore ((say 1 = 2 || say 2 = 2) = (say 3 = 3)); line "or on both sides";
  (match say 1, say 2 with 1, _ when say 3 = 4 -> line "no" | _, 2 when say 5 = 5 -> line "guards" | _ -> line "no");
  (match (say 1, say 2), say 3 with (1, 2), 3 -> line "a tuple in a tuple" | _ -> line "no"); (match Some (say 1, say 2) with Some (1, 2) -> line "a tuple in Some" | _ -> line "no");
  (let (x, y), z = (say 1, say 2), say 3 in ignore (x + y + z); line "let with a tuple in a tuple"); (let x = say 1 and y = say 2 in ignore (x + y); line "let and");
  (let rec l = say 1 :: m and m = say 2 :: l in ignore (List.hd l + List.hd m); line "let rec of values"); (let { a; b; _ } = { a = say 1; b = say 2; f = 0. } in ignore (a + b); line "let with a record");
  ignore [ say 1; say 2; say 3 ]; line "a list"; ignore [| say 1; say 2; say 3 |]; line "an array"; ignore (`A (say 1, say 2)); line "a variant"; ignore (say 1, lazy (say 2)); line "lazy";
  ignore (string_of_int (say 1) ^ string_of_int (say 2) ^ string_of_int (say 3)); line "texts"; ignore (Printf.sprintf "%d %d" (say 1) (say 2)); line "sprintf"; ignore (max (say 1) (say 2)); line "max";
  ignore (compare (say 1, say 2) (say 3, say 4)); line "compare"; ignore (1. +. float_of_int (say 1) *. float_of_int (say 2)); line "numbers with a fraction"; ignore (Int64.add (Int64.of_int (say 1)) (Int64.of_int (say 2))); line "int64";
  (try ignore (say 1 / opaque 0 + say 2) with Division_by_zero -> print_string "division"); line " a division by zero"; (try ignore (say 1 + say 2 / opaque 0) with Division_by_zero -> print_string "division"); line " on the right";
  (try ignore (failwith "left" + failwith "right") with e -> show e); line " both sides fail"; (try ignore [ failwith "one"; failwith "two" ] with e -> show e); line " both items fail"; (try ignore (failwith "function" (failwith "argument")) with e -> show e); line " both fail";
  (try ignore (List.hd (opaque []) + int_of_string "x") with e -> show e); line " two that fail in a library"; (try ignore ((opaque [| 1 |]).(3) + 1 / opaque 0) with Division_by_zero -> print_string "division" | e -> show e); line " bounds and division"

let () =
  (try let Some x, y = (ignore (say 1); opaque None), say 2 in ignore (x + y) with Match_failure _ -> print_string "no match"); line " let with two parts, the left one does not fit";
  (try let x, Some y = say 1, (ignore (say 2); opaque None) in ignore (x + y) with Match_failure _ -> print_string "no match"); line " let with two parts, the right one does not fit";
  (try let Some x, Some y = (ignore (say 1); opaque None), (ignore (say 2); opaque None) in ignore (x + y) with Match_failure _ -> print_string "no match"); line " let with two parts, none fits";
  (try let Some x, (y, 3) = (ignore (say 1); Some 1), (say 2, say 4) in ignore (x + y) with Match_failure _ -> print_string "no match"); line " let with a part that has parts";
  (let lazy x, y = lazy (say 1), say 2 in ignore (x + y)); line "let with a lazy part on the left"; (let x, lazy y = say 1, lazy (say 2) in ignore (x + y)); line "let with a lazy part on the right";
  (try let Some x, y = if say 1 = 1 then opaque None, say 2 else Some 3, 4 in ignore (x + y) with Match_failure _ -> print_string "no match"); line " let with the parts in a branch";
  (let p = say 1, say 2 in let 1, y = p in ignore y); line "let with a pair that is there already"
