(* Writes [Ir] as Blood. *)

open Ir

type exit_ = Fall  (** the value of the block *) | Return | Break

type mode = {
  exit : exit_;
  tail : bool;  (** nothing is left to do in the function after this *)
  leave : bool;  (** the value is the function's result, so [return] can give it early *)
}

let inner = { exit = Fall; tail = false; leave = false }

type c = {
  f : fn;
  space : string;  (** what does not need to be written before a name: the namespace *)
  buf : Buffer.t;
  mutable ind : int;
  names : (int, string) Hashtbl.t;
  mutable scope : (string * var) list;
  slots : (int, int) Hashtbl.t;
  mutable depth : int;  (** how many words of the stack of roots are in use *)
  mutable deepest : int;
  mutable temps : int;
  mutable wraps : bool;
  mutable varying : bool list;  (** which parameters change when the function calls itself *)
  mutable last : exp option;  (** a call after which the function has nothing to do *)
  flush : c -> Location.t -> unit;  (** writes the comments that come before a place *)
}

let line c s =
  let put s =
    Buffer.add_string c.buf (String.make (4 * c.ind) ' ');
    Buffer.add_string c.buf s;
    Buffer.add_char c.buf '\n'
  in
  if !Check.cover <> "" && c.f.feff.vm then (List.iter put (Check.covers c.f ~nested:(c.ind > 1) s); put (Check.arrive s)) else put s

(** Runs something that writes, and returns what it wrote. *)
let capture c f =
  let c' = { c with buf = Buffer.create 100 } in
  let r = f c' in
  c.temps <- c'.temps;
  c.deepest <- max c.deepest c'.deepest;
  c.wraps <- c.wraps || c'.wraps;
  r, Buffer.contents c'.buf

(** Writes one level further in. What is found out there about the function counts for all of it. *)
let within c f =
  let b = { c with ind = c.ind + 1 } in
  let r = f b in
  c.temps <- b.temps;
  c.deepest <- max c.deepest b.deepest;
  c.wraps <- c.wraps || b.wraps;
  r

(* ---------------------------------------------------------------- names *)

let occurs v e =
  let r = ref false in
  Analyze.iter_exp
    (fun e ->
      match e.d with
      | Var w | Assign (w, _) -> if w == v then r := true
      | Call (f, _) -> if List.memq v f.free then r := true
      | FnVal f -> if f.free <> [] && (if f.named then f.cvar == v else List.memq v f.free) then r := true
      | LetFun (l, _) -> if List.exists (fun f -> f.valued && List.memq v f.free) l then r := true
      | _ -> ())
    e;
  !r

let occurs_steps v l =
  occurs v (mk V (Cases l))

let declare c v used =
  let base = Names.ident v.vname in
  let base = if String.length base > 0 && base.[0] >= 'A' && base.[0] <= 'Z' then String.uncapitalize_ascii base ^ "_" else base in
  let base = if Hashtbl.mem Names.reserved base then base ^ "_" else base in
  let rec go n =
    let s = if n = 0 then base else base ^ (if base.[String.length base - 1] >= '0' && base.[String.length base - 1] <= '9' then "_" else "") ^ string_of_int n in
    match List.assoc_opt s c.scope with
    | Some w when w != v && used w -> go (n + 1)
    | _ -> s
  in
  let s = go 0 in
  Hashtbl.replace c.names v.vid s;
  c.scope <- (s, v) :: c.scope;
  s

let rooted c v = Hashtbl.mem c.f.rooted v.vid

let name c v = match Hashtbl.find_opt c.names v.vid with Some s -> s | None -> failwith (Printf.sprintf "%s: variable %s has no name" c.f.fname v.vname)

let temp c =
  let rec go () =
    c.temps <- c.temps + 1;
    let s = "t" ^ string_of_int c.temps in
    if List.mem_assoc s c.scope then go () else s
  in
  go ()

let last_part s = match String.rindex_opt s '.' with Some i -> String.sub s (i + 1) (String.length s - i - 1) | None -> s
let module_part s = match String.rindex_opt s '.' with Some i -> String.sub s 0 i | None -> ""

(** The shortest name that Blood understands here. *)
let global_name c full =
  let l = last_part full in
  if module_part full = c.f.fmod && (not (List.mem_assoc l c.scope)) && not (Hashtbl.mem Names.reserved l || Hashtbl.mem Prims.plain l) then l else full

(* ---------------------------------------------------------------- numbers *)

(** How many bits a number needs, with its sign. Up to 63 is what OCaml has. *)
let rec bits e =
  let const n =
    let n = if n < 0 then -(n + 1) else n in
    let rec go k = if k >= 63 || n lsr k = 0 then k + 1 else go (k + 1) in
    go 0
  in
  match e.d with
  | Int n -> const n
  | Char _ -> 9
  | Var v -> v.bits
  | Named (_, x) -> bits x
  | Op ({ name = "strlen" | "alen" | "size" | "objsize" | "falen"; _ }, _) -> 58
  | Op ({ name = "sget" | "bget" | "sgetu" | "bgetu"; _ }, _) -> 9
  | Op ({ name = "cmp" | "cmpf" | "cmpj" | "cmps" | "compare"; _ }, _) -> 2
  | Op ({ name = "andint"; _ }, [ a; b ]) -> ( match a.d, b.d with _, Int n when n >= 0 -> const n | Int n, _ when n >= 0 -> const n | _ -> max (min 63 (bits a)) (min 63 (bits b)))
  | Op ({ name = "orint" | "xorint"; _ }, [ a; b ]) -> max (min 63 (bits a)) (min 63 (bits b))
  | Op ({ name = "asrint"; _ }, [ a; { d = Int k; _ } ]) when k >= 0 && k < 63 -> max 1 (min 63 (bits a) - k)
  | Op ({ name = "lsrint"; _ }, [ _; { d = Int k; _ } ]) when k > 0 && k < 63 -> 64 - k
  | Op ({ name = "modint"; _ }, [ _; { d = Int k; _ } ]) when k > 0 -> const k
  | Op ({ name = "divint"; _ }, [ a; { d = Int k; _ } ]) when k > 0 -> min 63 (bits a)
  | Op ({ name = "addint" | "subint"; _ }, [ a; b ]) -> 1 + max (bits a) (bits b)
  | Op ({ name = "succint" | "predint" | "negint"; _ }, [ a ]) -> 1 + bits a
  | Op ({ name = "mulint"; _ }, [ a; b ]) -> bits a + bits b
  | Conv { r = B; _ } -> 2
  | _ -> 63

let ring e = match e.d with Op ({ name = "addint" | "subint" | "mulint" | "negint" | "succint" | "predint"; _ }, _) -> true | _ -> false

(* ---------------------------------------------------------------- expressions *)

let paren need (s, p) = if p >= need then s else "(" ^ s ^ ")"

let type_name = function I -> "i64" | B -> "bool" | F -> "f64" | V -> "V" | U -> "()"

let sp c = if c.depth = 0 then "sp" else (c.wraps <- true; Printf.sprintf "sp + %d" c.depth)

(** For a call that is the last thing a function does. What the function kept for the collector is not needed any more, and the
    call gets its place, as in OCaml. *)
let leaving c e = match c.last with Some x when x == e -> { c with depth = 0 } | _ -> c

let same_group (f : fn) (g : fn) = match f.group, g.group with Some a, Some b -> a == b | _ -> false

let char_text ch =
  match ch with
  | '\'' -> "'\\''" | '\\' -> "'\\\\'" | '\n' -> "'\\n'" | '\t' -> "'\\t'" | '\r' -> "'\\r'"
  | c when c >= ' ' && c < '\127' -> Printf.sprintf "'%c'" c
  | c -> string_of_int (Char.code c)

let unit_ref = ref ""

let const_text k =
  match k with
  | Cint n -> Printf.sprintf "V.int(%d)" n
  | Cstr s -> Printf.sprintf "lit(%s, %s)" (Data.value !unit_ref k) (Text.quote (if Data.printable s then Data.short s else ""))
  | Cexn d -> d.xname
  | Cfn f -> Printf.sprintf "fun(%s, \"%s\")" (Data.value !unit_ref k) f.fname
  | Cblock (0, []) -> "V.ATOM"
  | _ -> let d = Data.describe k in Printf.sprintf "lit(%s, %s)" (Data.value !unit_ref k) (Text.quote (if Data.printable d then Data.short d else ""))

(** Converts the text of a value. *)
let convert c from to_ (s, p) =
  if from = to_ then s, p
  else
    let post m = paren 10 (s, p) ^ m, 10 in
    match from, to_ with
    | I, V -> Printf.sprintf "V.int(%s)" s, 10
    | B, V -> Printf.sprintf "V.bool(%s)" s, 10
    | F, V -> Printf.sprintf "vm.flt(%s, %s)" s (sp c), 10
    | V, I -> post ".i()"
    | V, B -> post ".b()"
    | V, F -> post ".fl(vm)"
    | B, I -> Printf.sprintf "V.bool(%s).i()" s, 10
    | I, B -> Printf.sprintf "V.int(%s).b()" s, 10
    | U, V when s = "" || s = "UNIT" -> "UNIT", 10
    | _ -> failwith (Printf.sprintf "%s: conversion of %s to %s" c.f.fname (type_name from) (type_name to_))

let fill_template c (o : op) texts =
  let b = Buffer.create 50 in
  (* The place of the next free root. *)
  let t = if o.oeff.gc then String.concat (sp c) (Text.split_word "sp" o.text) else o.text in
  let n = String.length t in
  let infix = o.prec < 9 in
  let i = ref 0 in
  while !i < n do
    if t.[!i] = '%' && !i + 1 < n && t.[!i + 1] >= '0' && t.[!i + 1] <= '9' then begin
      let j = ref (!i + 1) in
      while !j < n && t.[!j] >= '0' && t.[!j] <= '9' do incr j done;
      let k = int_of_string (String.sub t (!i + 1) (!j - !i - 1)) in
      let need =
        if !j < n && t.[!j] = '.' then 10
        else if o.prec = 9 then 9
        else if infix then if !i = 0 then (if o.prec <= 2 then o.prec + 1 else o.prec) else o.prec + 1
        else -10
      in
      let s, p = List.nth texts k in
      Buffer.add_string b (paren need (s, p));
      i := !j
    end
    else begin
      Buffer.add_char b t.[!i];
      incr i
    end
  done;
  let s = Buffer.contents b in
  if o.oeff.fail then s ^ "?", 10 else s, o.prec

let label_text = function
  | Lcon ("", n) -> string_of_int n
  | Lcon (n, _) -> n
  | Lint n -> string_of_int n
  | Lchar ch -> char_text ch
  | Lvariant (n, _) -> "Q." ^ n

(** Whether these are all the constructors that there are, for the types whose constructors have no names of their own in Blood. *)
let all_labels r ls =
  let has n = List.exists (function Lcon (m, _) -> m = n | _ -> false) ls in
  if r = B then List.length ls > 1 else (has "[]" && has "::") || (has "None" && has "Some")

(** A test for constructors. *)
let test_text (s, p) r ls =
  match ls with
  | _ when all_labels r ls -> "true", 10
  | [ Lcon (_, k) ] when r = B -> if k = 3 then s, p else "!" ^ paren 9 (s, p), 9
  | [ Lcon ("[]", _) ] -> paren 2 (s, p) ^ " == NIL", 1
  | [ Lcon ("::", _) ] -> paren 2 (s, p) ^ " != NIL", 1
  | [ Lcon ("None", 1) ] -> paren 2 (s, p) ^ " == NONE", 1
  | [ Lcon ("Some", 0) ] -> paren 2 (s, p) ^ " != NONE", 1
  | (Lint _ | Lchar _) :: _ ->
      let ord = function Lint n -> n | Lchar ch -> Char.code ch | _ -> 0 in
      let l = List.sort_uniq (fun a b -> compare (ord a) (ord b)) ls in
      let rec runs = function
        | [] -> []
        | x :: l -> ( match runs l with (y, z) :: r when ord y = ord x + 1 -> (x, z) :: r | r -> (x, x) :: r)
      in
      let s = paren 3 (s, p) in
      let one x = Printf.sprintf "%s == %s" s (label_text x) in
      let parts =
        List.concat_map
          (fun (x, y) -> if x = y then [ one x, 1 ] else if ord y = ord x + 1 then [ one x, 1; one y, 1 ] else [ Printf.sprintf "%s >= %s && %s <= %s" s (label_text x) s (label_text y), 0 ])
          (runs l)
      in
      (match parts with [ x ] -> x | l -> String.concat " || " (List.map (paren 0) l), -1)
  | _ ->
      let variant = List.exists (function Lvariant _ -> true | _ -> false) ls in
      let consts = List.for_all (function Lcon (_, k) -> k land 1 = 1 | _ -> false) ls in
      let s = if variant then Printf.sprintf "vm.variant(%s)" s else if consts then paren 10 (s, p) ^ ".v" else Printf.sprintf "vm.con(%s)" s in
      let parts = List.map (fun l -> Printf.sprintf "%s == %s" s (label_text l)) ls in
      if List.length parts = 1 then List.hd parts, 1 else String.concat " || " parts, -1

(** Things that the runtime does not have although the program could need them. *)
let missing : (string, unit) Hashtbl.t = Hashtbl.create 10

(** The codes of functions that got so many arguments. *)
let given_codes : (int * int, int) Hashtbl.t = Hashtbl.create 1000

(** The largest number of arguments in a call of an unknown function. *)
let most = ref 0

let single_line s = not (String.contains s '\n')

(** Whether an expression can be written without statements before it, and is short. *)
let flat ?(size = 40) e =
  let left = ref size in
  let rec go e =
    decr left;
    !left > 0 && (not (diverges e))
    &&
    match e.d with
    | FnVal f -> f.free = [] || f.named || not (Analyze.boxes f)
    | Var _ | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Named _ | Glob _ -> true
    | Conv a -> (e.r <> U && a.r <> U) && go a
    | Test (a, _) -> go a
    | Call (_, l) | Op (_, l) | Block (_, _, l) -> args l
    | List (l, a) -> args (l @ [ a ])
    | Apply (a, l) -> args ~func:true (l @ [ a ])
    | And (a, b) | Or (a, b) -> go a && go b
    | If (a, b, c) -> e.r <> U && go a && go b && go c
    | _ -> false
  and args ?(func = false) l = List.for_all (fun a -> a.r <> U || a.d = Unit) l && (Analyze.plan ~func l).first = [] && List.for_all go l in
  go e

let rec value c r e : string * int =
  let s, p = value_ c r e in
  Check.tag e s, p

and value_ c r e =
  match e.d with
  | _ when diverges e && (match e.d with Trap _ -> false | _ -> true) ->
      stmt c e;
      (match r with V -> "V.never()", 10 | I -> "V.never().i()", 10 | B -> "V.never().b()", 10 | F -> "0.0", 10 | U -> "", 10)
  | _ when e.r <> r -> (
      match r, e.r with
      | U, _ -> stmt c e; "", 10
      | _, U -> stmt c e; (match r with V -> "UNIT", 10 | _ -> failwith "unit as a number")
      | _ -> value c r (coerce r e))
  | Conv x -> convert c x.r r (value c x.r x)
  | Var v -> name c v, 10
  | Unit -> "", 10
  | Int n -> string_of_int n, if n < 0 then 9 else 10
  | Char ch -> char_text ch, 10
  | Bool b -> string_of_bool b, 10
  | Float s ->
      let x = float_of_string s in
      if Float.is_nan x then "std.f64.NAN", 10
      else if Float.is_integer x && Float.abs x < 1e15 then Printf.sprintf "%.1f" x, if x < 0. then 9 else 10
      else if Float.abs x = infinity then (if x > 0. then "std.f64.INFINITY", 10 else "-std.f64.INFINITY", 9)
      else Printf.sprintf "std.f64.from_bits(%Lu)" (Int64.bits_of_float x), 10
  | Const k -> const_text k, 10
  | Named (n, _) -> global_name c n, 10
  | Glob g -> Printf.sprintf "%s(vm)" (global_name c g.gname), 10
  (* All arrays without elements are the same block, and nothing has to be put into it. *)
  | StandIn s -> (match words s with 0 -> "V.ATOM" | n -> Printf.sprintf "vm.dummy(%d, %s)" n (sp c)), 10
  | FnVal f -> if f.free = [] then const_text (Cfn f), 10 else if f.named then name c f.cvar, 10 else closure c f (fun _ -> None), 10
  | Call (f, l) ->
      let xs = List.map2 (fun (p : var) a -> p, coerce p.vrepr a) f.params l in
      let texts = operands c e (List.map (fun ((p : var), a) -> p.vrepr, a) xs) in
      call_text (leaving c e) f (List.filter_map (fun ((p : var), t) -> if p.vrepr = U then None else Some (fst t)) (List.map2 (fun (p, _) t -> p, t) xs texts))
  | Apply (f, l) -> (
      let n = List.length l in
      most := max n !most;
      let texts = operands ~func:true c e (List.map (fun a -> V, a) l @ [ V, f ]) in
      let args = List.filteri (fun i _ -> i < n) texts and f = List.nth texts n in
      Printf.sprintf "vm.apply%d(%s, %s, %s)?" n (fst f) (String.concat ", " (List.map fst args)) (sp (leaving c e)), 10)
  | Send (o, m, l) ->
      let texts = operands ~front:true c e (List.map (fun a -> V, a) (o :: l)) in
      Printf.sprintf "vm.send%d(%s, M.%s, %s)?" (List.length l) (fst (List.hd texts)) (Names.ident m) (String.concat ", " (List.map fst (List.tl texts) @ [ sp (leaving c e) ])), 10
  | Op _ when ring e ->
      let s, p = arith c e in
      if bits e <= 63 then s, p else (c.wraps <- true; Printf.sprintf "i63(%s)" s, 10)
  | Op ({ name = "partial"; _ }, (({ d = FnVal g; _ } as fn) | { d = Conv ({ d = FnVal g; _ } as fn); _ }) :: l) when g.free = [] ->
      (* It has a code of its own. *)
      let texts = List.map fst (operands c e (List.map (fun a -> V, a) l)) in
      Printf.sprintf "vm.closure(%d, %s, [%s], %s)" (Hashtbl.find given_codes (g.fid, List.length l)) (Check.tag fn (Printf.sprintf "\"%s\"" (last_part g.fname))) (String.concat ", " texts) (sp c), 10
  | Op (o, l) ->
      let texts = operands c e (List.map2 (fun r a -> r, a) o.args l) in
      if o.name = "absent" then Hashtbl.replace missing (List.nth (String.split_on_char '"' o.text) 1) ();
      fill_template c o texts
  | Block (tag, n, l) -> (
      let texts = List.map fst (operands c e (List.map (fun a -> V, a) l)) in
      let args = String.concat ", " texts in
      match n, List.length l with
      | "Some", 1 -> Printf.sprintf "vm.some(%s, %s)" args (sp c), 10
      | "ref", 1 -> Printf.sprintf "vm.new_ref(%s, %s)" args (sp c), 10
      | _, k when k >= 1 && k <= 8 -> (if tag = 0 && (n = "" || String.contains n ' ') then Printf.sprintf "vm.tuple%d(%s, %s)" k args (sp c) else Printf.sprintf "vm.new%d(%s, %s, %s)" k (if n = "" then string_of_int (2 * tag) else n) args (sp c)), 10
      | _ -> Printf.sprintf "vm.new(%d, [%s], %s)" (2 * tag) args (sp c), 10)
  | List (l, t) -> (
      let k = List.length l in
      let texts = List.map fst (operands c e (List.map (fun a -> V, a) (l @ [ t ]))) in
      let items = List.filteri (fun i _ -> i < k) texts and tail = (let s = List.nth texts k in if Check.plain s = "V.int(0)" then Check.instead s "NIL" else s) in
      match items with
      | [ x ] -> Printf.sprintf "vm.cons(%s, %s, %s)" x tail (sp c), 10
      | _ -> Printf.sprintf "vm.list([%s], %s, %s)" (String.concat ", " items) tail (sp c), 10)
  | Test (a, ls) -> always a ls; test_text (value c a.r a) a.r ls
  | And (a, b) | Or (a, b) -> (
      let is_and = match e.d with And _ -> true | _ -> false in
      if flat b then
        let x = value c B a in
        let y = value c B b in
        let p = if is_and then 0 else -1 in
        paren p x ^ (if is_and then " && " else " || ") ^ paren (p + 1) y, p
      else hoist c r (mk ~loc:e.loc B (if is_and then If (a, b, mk B (Bool false)) else If (a, mk B (Bool true), b))))
  | If (a, x, y) when r <> U && flat e ->
      let t = value c B a in
      let tx = value c r x in
      let ty = value c r y in
      Printf.sprintf "if %s { %s } else { %s }" (head_text (fst t)) (fst tx) (fst ty), -5
  | Trap s -> (match r with V -> Printf.sprintf "V.trap(%S)" s, 10 | I -> Printf.sprintf "V.trap(%S).i()" s, 10 | B -> Printf.sprintf "V.trap(%S).b()" s, 10 | F -> "0.0", 10 | U -> Printf.sprintf "let _ = V.trap(%S)" s, 10)
  | _ -> hoist c r e

(** A test for all constructors is always true, and the value is not written. *)
and always e ls = if all_labels e.r ls then Check.excuse_unused ~why:"are matched where only one case is left" e

(** Braces in a condition would start a block. *)
and head_text s = if String.contains s '{' then "(" ^ s ^ ")" else s

(** Text of arithmetic that may not fit into 63 bits yet. *)
and arith c e =
  match e.d with
  | Op (o, l) when ring e ->
      let texts = operands ~arith:true c e (List.map (fun a -> I, a) l) in
      let s, p = fill_template c o texts in
      Check.tag e s, p
  | _ -> value c I e

and hoist c r e =
  let t = temp c in
  let v = var t r in
  Hashtbl.replace c.names v.vid t;
  c.scope <- (t, v) :: c.scope;
  bind_to c t r e None;
  t, 10

(** Whether operands that are written like this are evaluated in the order in which OCaml evaluates them, see [Check.operands]. *)
and look_at_order ~func c e (p : Analyze.plan) ea =
  let n = Array.length ea in
  let first = List.map fst p.first in
  let rest = List.filter (fun i -> not (List.mem i first)) (List.init n Fun.id) in
  (* Blood goes from left to right, and a function that is not known stands before its arguments. *)
  let mine = first @ (if func && List.mem (n - 1) rest then (n - 1) :: List.filter (fun i -> i <> n - 1) rest else rest) in
  let rec go = function
    | i :: later ->
        List.iter
          (fun j ->
            if not (Analyze.any_order ea.(i) ea.(j)) then begin
              incr Check.written_pairs;
              let rec before = function x :: l -> x = i || (x <> j && before l) | [] -> false in
              if not (before mine) then Check.complain "%s: in %s the operands %d and %d are written in the wrong order" (Check.place ea.(i).loc) c.f.fname (i + 1) (j + 1)
            end)
          later;
        go later
    | [] -> ()
  in
  go (Check.operands e n)

(** Evaluates operands in OCaml's order and returns their texts. *)
and operands ?(front = false) ?(func = false) ?(arith = false) c (e : exp) (args : (repr * exp) list) =
  let es = List.map (fun (r, a) -> coerce r a) args in
  let p = Analyze.plan ~front ~func es in
  (* What needs lines of its own comes before the line with the main operand. If that one may collect, it waits like the first ones. *)
  let p =
    if p.main >= 0 && (Analyze.eff (List.nth es p.main)).gc then
      let waits = List.filter (fun (i, a) -> i <> p.main && (not (List.mem_assoc i p.first)) && Analyze.loose a && not (flat ~size:max_int a)) (List.mapi (fun i a -> i, a) es) in
      { p with first = p.first @ waits }
    else p
  in
  let texts = Array.make (List.length es) ("", 10) in
  let rs = Array.of_list (List.map fst args) in
  let ea = Array.of_list es in
  look_at_order ~func c e p ea;
  let text i = if arith && ring ea.(i) then arith_ c ea.(i) else value c rs.(i) ea.(i) in
  let rec go = function
    | [] -> ()
    | (i, a) :: rest ->
        let later = List.exists (fun (_, a) -> (Analyze.eff a).gc) rest || (p.main >= 0 && (Analyze.eff ea.(p.main)).gc) in
        (if rs.(i) = U then stmt c a
         else begin
           let t = temp c in
           let v = var t rs.(i) in
           v.bits <- min 63 (bits a);
           Hashtbl.replace c.names v.vid t;
           c.scope <- (t, v) :: c.scope;
           let number = match a.d with Conv { r = I | B; _ } | Const _ -> true | _ -> false in
           if later && rs.(i) = V && not number then begin
             let d = c.depth in
             bind_to c t V a (Some d);
             c.depth <- d + 1
           end
           else bind_to c t rs.(i) a None;
           texts.(i) <- t, 10
         end);
        go rest
  in
  go p.first;
  (* A value of type unit has no text: what is done for it stands before. *)
  let text i = if rs.(i) = U then (if Analyze.droppable ea.(i) then Check.excuse_unused ea.(i) else stmt c ea.(i); "", 10) else text i in
  if p.main >= 0 then texts.(p.main) <- text p.main;
  Array.iteri (fun i _ -> if i <> p.main && not (List.mem_assoc i p.first) then texts.(i) <- text i) ea;
  Array.to_list texts

and arith_ c e = arith c e

and context c (f : fn) = (if f.feff.vm then [ "vm" ] else []) @ if f.feff.gc then [ sp c ] else []

and call_text c f args =
  let extra = List.map (fun v -> name c v) f.free in
  let s = Printf.sprintf "%s(%s)%s" (global_name c f.fname) (String.concat ", " (args @ extra @ context c f)) (if f.feff.fail then "?" else "") in
  match f.group with
  | Some g -> Printf.sprintf "%s(%s%s)%s" (global_name c g.finish) s (String.concat "" (List.map (fun x -> ", " ^ x) (context c f))) (if f.feff.fail then "?" else ""), 10
  | None -> s, 10

(** The variables around a function, as values. A number with a fraction becomes a block, before the others are written. *)
and free_values c f missing =
  List.map
    (fun v ->
      match missing v with
      | Some t -> t
      | None when v.vrepr = F ->
          let t = temp c in
          c.scope <- (t, v) :: c.scope;
          line c (Printf.sprintf "let %s = vm.flt(%s, %s).keep(vm, %s)" t (name c v) (sp c) (sp c));
          c.depth <- c.depth + 1;
          c.deepest <- max c.deepest c.depth;
          t
      | None -> fst (convert c v.vrepr V (name c v, 10)))
    f.free

(** A closure for a function that uses variables around it. *)
and closure c f missing =
  let vs = free_values c f missing in
  Printf.sprintf "vm.closure(%d, \"%s\", [%s], %s)" f.code (last_part f.fname) (String.concat ", " vs) (sp c)

(* ---------------------------------------------------------------- blocks *)

(** [let name = e], on as many lines as it takes. With a slot, the value becomes a root. *)
and bind_to c n r e slot =
  let d = c.depth in
  let ty = match r with I | F -> ": " ^ type_name r | _ -> "" in
  c.flush c e.loc;
  (match (coerce r e).d with
  | (If _ | Cases _ | Try _ | Let _ | Seq _ | LetFun _) when not (diverges e) && not (short_if c r e) ->
      complex c (Printf.sprintf "let %s%s = " n ty) inner r (coerce r e);
      c.depth <- d;
      Option.iter (fun k -> let s = { c with depth = k } in line c (Printf.sprintf "vm.root(%s, %s)" (sp s) n); if k > 0 then c.wraps <- true) slot
  | _ ->
      let t = value c r e in
      c.depth <- d;
      let t = match slot with None -> fst t | Some k -> let s = { c with depth = k } in let x = paren 10 t ^ Printf.sprintf ".keep(vm, %s)" (sp s) in if k > 0 then c.wraps <- true; x in
      line c (Printf.sprintf "let %s%s = %s" n ty t));
  c.depth <- d

and short_if _ r e = match (coerce r e).d with If _ -> flat (coerce r e) | _ -> false

(** Declares a variable of the program. *)
and let_var c v e used =
  let slot = if rooted c v then Some c.depth else None in
  let e = coerce v.vrepr e in
  if (not v.vmut) && v.vrepr = I then v.bits <- min 63 (bits e);
  (* The old meaning of the name holds in the definition. *)
  let old = c.scope in
  let n = declare c v used in
  let scope = c.scope in
  c.scope <- old;
  bind_to c n v.vrepr e slot;
  c.scope <- scope;
  if rooted c v then begin
    Hashtbl.replace c.slots v.vid c.depth;
    c.depth <- c.depth + 1;
    c.deepest <- max c.deepest c.depth
  end

and scoped c f =
  let scope = c.scope and depth = c.depth in
  let r = f () in
  c.scope <- scope;
  c.depth <- depth;
  r

(** The end of a path through a block. *)
and deliver c m r (s, _) =
  match m.exit with
  (* Blood makes a jump of a call at the end of a function, but in a block inside of it only if it says so. *)
  | Fall when m.leave && m.tail && c.ind > 1 && String.ends_with ~suffix:")?" (Check.plain s) -> line c ("return " ^ s)
  | Fall -> if s <> "" then line c s
  | Return -> if r = U then (if s <> "" then line c s; line c "return") else line c ("return " ^ s)
  | Break -> if r = U then (if s <> "" then line c s; line c "break") else line c ("break " ^ s)

(** The contents of a block whose value is an expression. *)
and block c m r e =
  match e.d with
  | Let (v, a, b) when a.r <> U || v.vrepr <> U ->
      let d = c.depth in
      let_var c v a (fun w -> occurs w b);
      block c m r b;
      c.depth <- d
  | Let (_, a, b) -> stmt c a; block c m r b
  | Seq (a, b) -> stmt c a; if not (diverges a) then block c m r b
  | LetFun (l, b) ->
      let d = c.depth in
      closures c l b;
      block c m r b;
      c.depth <- d
  | Call (f, l) when f == c.f && m.tail && c.f.loops ->
      c.flush c e.loc;
      let xs = List.map2 (fun (p : var) a -> p, coerce p.vrepr a) f.params l in
      let texts = operands c e (List.map (fun ((p : var), a) -> p.vrepr, a) xs) in
      List.iteri (fun i ((p : var), a) -> match a.d with Var v when v == p && not (List.nth c.varying i) -> Check.excuse "are parameters that stay the same when a function calls itself" a | _ -> ()) xs;
      let l = List.filteri (fun i _ -> List.nth c.varying i) (List.map2 (fun ((p : var), _) t -> p, t) xs texts) in
      line c (Check.tag e @@ Printf.sprintf "continue(%s)" (String.concat ", " (List.filter_map (fun ((p : var), t) -> if p.vrepr = U then None else Some (fst t)) l)))
  | Call (f, l) when m.tail && same_group c.f f ->
      c.flush c e.loc;
      let d = c.depth in
      let given = List.map2 (fun (p : var) a -> if p.vrepr = U then U, coerce U a else V, coerce V (coerce p.vrepr a)) f.params l in
      if Analyze.boxes f then failwith (f.fname ^ ": a number with a fraction around a function of a circle");
      let texts = List.filter (fun (t, _) -> t <> "") (operands c e given) @ List.map (fun (v : var) -> convert c v.vrepr V (name c v, 10)) f.free in
      c.depth <- d;
      let rec place i = function g :: _ when g == f -> i | _ :: l -> place (i + 1) l | [] -> assert false in
      deliver c m r (Check.tag e @@ Printf.sprintf "vm.next(%d, \"%s\", [%s])" (place 0 (Option.get f.group).members) (last_part f.fname) (String.concat ", " (List.map fst texts)), 10)
  | _ when diverges e -> stmt c e
  | If _ | Cases _ | Try _ -> complex c "" m r e
  | (Call _ | Op _) when r = U && e.r = U && m.tail && m.leave && (Analyze.eff e).fail ->
      (* The same for a function without a result. *)
      c.flush c e.loc;
      let d = c.depth in
      c.last <- Some e;
      let s = value c U e in
      c.depth <- d;
      if String.ends_with ~suffix:")?" (Check.plain (fst s)) then (if m.exit = Fall && c.ind = 1 then line c (fst s) else line c ("return " ^ fst s)) else deliver c m r s
  | _ when r = U || e.r = U ->
      if m.tail then c.last <- Some (call_of e);
      stmt c e;
      deliver c m r (if r = U then "", 10 else "UNIT", 10)
  | _ ->
      c.flush c e.loc;
      let d = c.depth in
      if m.tail then c.last <- Some (call_of e);
      let t = value c r e in
      c.depth <- d;
      deliver c m r t

and call_of e = match e.d with Conv a | And (_, a) | Or (_, a) -> call_of a | _ -> e

(** Makes the closures of local functions that are used as values. *)
and closures c l b =
  let need = List.filter (fun f -> f.valued && f.free <> []) l in
  List.iter
    (fun f ->
      let used w = occurs w b || List.exists (fun g -> List.memq w g.free) l in
      let n = declare c f.cvar used in
      ignore n)
    need;
  let made = ref [] in
  List.iter
    (fun f ->
      let n = name c f.cvar in
      (* Functions that refer to each other: the ones that do not exist yet are filled in later. *)
      let missing v = if List.exists (fun g -> g.cvar == v) need && not (List.memq v !made) then Some "UNIT" else None in
      let t = closure c f missing in
      let t = if rooted c f.cvar then t ^ Printf.sprintf ".keep(vm, %s)" (sp c) else t in
      line c (Printf.sprintf "let %s = %s" n t);
      if rooted c f.cvar then c.depth <- c.depth + 1;
      made := f.cvar :: !made)
    need;
  let made = ref [] in
  List.iter
    (fun f ->
      List.iteri (fun i v -> if List.exists (fun g -> g.cvar == v) need && not (List.memq v !made) then line c (Printf.sprintf "vm.patch(%s, %d, %s)" (name c f.cvar) (i + 1) (name c v))) f.free;
      made := f.cvar :: !made)
    need

(** The text between braces: on the same line if it is short. *)
and braces c m r e = braces_of c (fun c -> block c m r e)

and braces_of c f =
  let temps = c.temps in
  let (), s = capture c (fun c' -> within c' f) in
  c.temps <- temps;
  let t = String.trim s in
  let seen = Check.plain t in
  if t = "" then "{}"
  else if single_line t && String.length seen < 100 && not (String.length seen > 1 && seen.[0] = '/' && seen.[1] = '/') then "{ " ^ t ^ " }"
  else "{\n" ^ s ^ String.make (4 * c.ind) ' ' ^ "}"

(** Blood wants to see a way out of a loop, also where there is none. *)
and way_out how r = Printf.sprintf "if endless() { %s%s }" how (match r with U -> "" | V -> " UNIT" | I -> " 0" | B -> " false" | F -> " 0.0")

(** Can control get from the end of these steps to what comes after them? *)
and falls = function
  | [] -> true
  | Done _ :: _ -> false
  | [ Switch (_, arms, complete) ] -> (not complete) || List.exists (fun (_, l) -> falls l) arms
  | (Bind (_, a)) :: l -> (not (diverges a)) && falls l
  | _ :: l -> falls l

(** Whether the steps are just nested choices, with nothing after a choice. *)
and straight = function
  | [ Done _ ] -> true
  | [ Switch (_, arms, true) ] -> List.for_all (fun (_, l) -> straight l) arms
  | Bind _ :: l -> straight l
  | [ When (_, a); Done _ ] -> straight a
  | When (_, a) :: l -> straight a && straight l
  | Attempt (_, _, _, h) :: l -> false && straight h && straight l
  | _ -> false

(** Writes an [if], a match or a [try]. [prefix] comes before its first word, such as [let x = ]. *)
and complex c prefix m r e =
  match e.d with
  | Let _ | Seq _ | LetFun _ ->
      let t = scoped c (fun () -> braces_long c (fun c -> block c m r e)) in
      line c (prefix ^ t)
  | If (cond, a, b) ->
      c.flush c cond.loc;
      let d = c.depth in
      let t = value c B cond in
      c.depth <- d;
      let head = Printf.sprintf "if %s " (head_text (fst t)) in
      if diverges a && prefix = "" && m.exit = Fall && not (diverges b) then begin
        (* The failure first, and then the rest without another level. *)
        line c (head ^ scoped c (fun () -> braces c inner r a));
        block c m r b
      end
      else begin
        let ta = scoped c (fun () -> braces c m r a) in
        let empty = r = U && b.d = Unit && m.exit = Fall in
        if empty then line c (prefix ^ head ^ ta)
        else begin
          (* [else if] stays on one level. *)
          let rec tail acc b =
            match b.d with
            | If (cond, x, y) when (not (diverges x)) -> (
                if not (flat cond) then acc ^ " else " ^ scoped c (fun () -> braces c m r b)
                else
                  let t = value c B cond in
                  let tx = scoped c (fun () -> braces c m r x) in
                  let acc = acc ^ Printf.sprintf " else if %s %s" (head_text (fst t)) tx in
                  if r = U && y.d = Unit && m.exit = Fall then acc else tail acc y)
            | _ -> acc ^ " else " ^ scoped c (fun () -> braces c m r b)
          in
          line c (prefix ^ tail (head ^ ta) b)
        end
      end
  | Cases l ->
      if m.exit <> Fall then steps c m r l
      else if straight l then (if prefix = "" then steps c m r l else straight_steps c prefix m r l)
      else if m.leave && prefix = "" then steps c m r l
      else begin
        (* A loop that runs once, so that a row can end it. *)
        let t =
          scoped c (fun () ->
              braces_long c (fun c ->
                  if Analyze.never e then line c (way_out "break" r);
                  steps c { exit = Break; tail = false; leave = false } r l))
        in
        line c (prefix ^ "loop " ^ t)
      end
  | Try (a, x, h) ->
      if not (Analyze.eff a).fail then (if prefix = "" then block c m r a else line c (prefix ^ scoped c (fun () -> braces_long c (fun c -> block c m r a))))
      else begin
        let ta = scoped c (fun () -> braces_long c (fun c -> block c { m with tail = false } r a)) in
        let th = scoped c (fun () -> handler c m r x (fun w -> occurs w h) (fun c -> block c m r h)) in
        line c (prefix ^ Check.(with_key (handler_key x)) "try " ^ ta ^ " catch " ^ th)
      end
  | _ -> assert false

and handler c m r x used body =
  ignore m; ignore r;
  braces_long c (fun c ->
      let (), s =
        capture c (fun c' ->
            let b = { c' with ind = c.ind + 1 } in
            let n = declare b x used in
            line b (Printf.sprintf "let %s = V.of(caught)%s" n (if rooted c x then Printf.sprintf ".keep(vm, %s)" (sp b) else ""));
            if rooted c x then b.depth <- b.depth + 1;
            body b;
            c'.temps <- b.temps; c'.deepest <- max c'.deepest b.deepest; c'.wraps <- c'.wraps || b.wraps)
      in
      line c ("caught => {\n" ^ s ^ String.make (4 * c.ind) ' ' ^ "}"))

and braces_long c f =
  let (), s = capture c (fun c' -> within c' f) in
  if String.trim s = "" then "{}" else "{\n" ^ s ^ String.make (4 * c.ind) ' ' ^ "}"

(** A value from nested choices, after a prefix. *)
and straight_steps c prefix m r l =
  match l with
  | [ Switch (e, arms, true) ] when List.length arms > 1 -> switch c prefix e arms true (fun c l -> steps c m r l)
  | [ When (cond, [ Done a ]); Done b ] -> complex c prefix m r (mk ~loc:cond.loc r (If (cond, a, b)))
  | When _ :: _ -> if_chain c prefix m r l
  | _ -> line c (prefix ^ scoped c (fun () -> braces_long c (fun c -> steps c m r l)))

and steps c m r l =
  match l with
  | [] -> ()
  | Done e :: _ -> block c m r e
  | Bind (v, a) :: rest ->
      let d = c.depth in
      let_var c v a (fun w -> occurs_steps w rest);
      steps c m r rest;
      c.depth <- d
  | [ Switch (e, [ (_, l) ], true) ] -> if Analyze.droppable e then Check.excuse_unused ~why:"are matched where only one case is left" e; steps c m r l
  | [ Switch (e, arms, true) ] -> switch c "" e arms true (fun c l -> steps c m r l)
  | [ When (cond, a); Done b ] when m.exit = Fall && straight a ->
      let d = c.depth in
      let t = value c B cond in
      c.depth <- d;
      let ta = scoped c (fun () -> braces_of c (fun c -> steps c m r a)) in
      if r = U && b.d = Unit then line c (Printf.sprintf "if %s %s" (head_text (fst t)) ta)
      else line c (Printf.sprintf "if %s %s else %s" (head_text (fst t)) ta (scoped c (fun () -> braces c m r b)))
  | When _ :: _ when m.exit = Fall && not m.leave -> if_chain c "" m r l
  | s :: rest ->
      (* What does not end here goes on below, so values have to leave early. *)
      let m' = if m.exit = Fall then { m with exit = Return } else m in
      (match s with
      | When (cond, a) ->
          c.flush c cond.loc;
          let d = c.depth in
          let t = value c B cond in
          c.depth <- d;
          line c (Printf.sprintf "if %s %s" (head_text (fst t)) (scoped c (fun () -> braces_of c (fun c -> steps c m' r a))))
      | Switch (e, arms, complete) -> switch c "" e arms (complete && false) (fun c l -> steps c m' r l)
      | Attempt (v, e, x, h) ->
          let used w = occurs_steps w rest in
          if not (Analyze.eff e).fail then (if v.vrepr = U then stmt c e else let_var c v e used)
          else begin
            c.flush c e.loc;
            let slot = c.depth in
            let ta = scoped c (fun () -> braces_long c (fun c -> block c inner v.vrepr e)) in
            let th = scoped c (fun () -> handler c m' r x (fun w -> occurs_steps w h) (fun c -> steps c m' r h)) in
            let n = declare c v used in
            let ty = match v.vrepr with I | F -> ": " ^ type_name v.vrepr | _ -> "" in
            line c ((if v.vrepr = U then "" else Printf.sprintf "let %s%s = " n ty) ^ Check.(with_key (handler_key x)) "try " ^ ta ^ " catch " ^ th);
            if rooted c v then begin
              line c (Printf.sprintf "vm.root(%s, %s)" (sp { c with depth = slot }) n);
              if slot > 0 then c.wraps <- true;
              c.depth <- slot + 1
            end
          end
      | Bind _ | Done _ -> assert false);
      steps c m r rest

(** Rows that are all conditions, as one long [if]. *)
and if_chain c prefix m r l =
  let rec go acc l =
    match l with
    | When (cond, a) :: rest when acc = "" || flat cond ->
        c.flush c cond.loc;
        let d = c.depth in
        let t = value c B cond in
        c.depth <- d;
        let ta = scoped c (fun () -> braces_of c (fun c -> steps c m r a)) in
        go (acc ^ Printf.sprintf "if %s %s else " (head_text (fst t)) ta) rest
    | _ -> acc ^ scoped c (fun () -> braces_of c (fun c -> steps c m r l))
  in
  line c (prefix ^ go "" l)

(** A choice by constructor. *)
and switch c prefix e arms complete body =
  c.flush c e.loc;
  List.iter (fun (ls, _) -> always e ls) arms;
  let d = c.depth in
  let t = value c e.r e in
  c.depth <- d;
  let many = List.exists (fun (ls, _) -> List.length ls > 8) arms in
  if List.length arms <= 2 || many || e.r = B then begin
    let n = List.length arms in
    let parts =
      List.mapi
        (fun i (ls, l) ->
          let b = scoped c (fun () -> braces_of c (fun c -> body c l)) in
          if complete && i = n - 1 && n > 1 then b else Printf.sprintf "if %s %s" (head_text (fst (test_text t e.r ls))) b)
        arms
    in
    line c (prefix ^ String.concat " else " parts)
  end
  else begin
    let variant = List.exists (fun (ls, _) -> List.exists (function Lvariant _ -> true | _ -> false) ls) arms in
    let number = List.exists (fun (ls, _) -> List.exists (function Lint _ | Lchar _ -> true | _ -> false) ls) arms in
    let consts = List.for_all (fun (ls, _) -> List.for_all (function Lcon (_, k) -> k land 1 = 1 | _ -> false) ls) arms in
    let s = if variant then Printf.sprintf "vm.variant(%s)" (fst t) else if number then head_text (fst t) else if consts && complete then paren 10 t ^ ".v" else Printf.sprintf "vm.con(%s)" (fst t) in
    line c (Printf.sprintf "%smatch %s {" prefix s);
    c.ind <- c.ind + 1;
    let n = List.length arms in
    List.iteri
      (fun i (ls, l) ->
        let b = scoped c (fun () -> braces_of c (fun c -> body c l)) in
        let p = String.concat " | " (List.map label_text ls) in
        if complete && i = n - 1 then line c (Printf.sprintf "_ => %s // %s" b p) else line c (Printf.sprintf "%s => %s" p b))
      arms;
    if not complete then line c "_ => {}";
    c.ind <- c.ind - 1;
    line c "}"
  end

(* ---------------------------------------------------------------- statements *)

(** Evaluates something for what it does. *)
and stmt c e =
  let d = c.depth in
  (match e.d with
  | Unit | Int _ | Const _ | Named _ | Var _ | Bool _ | Char _ | Float _ | FnVal _ -> Check.excuse_unused e
  | Seq (a, b) -> stmt c a; if not (diverges a) then stmt c b
  | Conv a -> stmt c a
  | Raise a ->
      c.flush c e.loc;
      let t = value c V a in
      line c (Check.tag e (Printf.sprintf "fail raise(%s)" (fst t)))
  | Let _ | LetFun _ ->
      let t = scoped c (fun () -> braces_long c (fun c -> block c inner U (coerce U e))) in
      line c t
  | If (cond, a, b) when diverges a && diverges b ->
      let t = value c B cond in
      c.depth <- d;
      line c (Printf.sprintf "if %s %s else %s" (head_text (fst t)) (scoped c (fun () -> braces c inner U a)) (scoped c (fun () -> braces c inner U b)))
  | If _ | Cases _ | Try _ -> complex c "" inner U (coerce U e)
  | While (cond, b) ->
      c.flush c e.loc;
      let t, before = capture c (fun c -> within c (fun c -> value c B cond)) in
      let body () = scoped c (fun () -> snd (capture c (fun c' -> within c' (fun c -> stmt c b)))) in
      if before = "" then begin
        line c (Printf.sprintf "while %s {" (head_text (fst t)));
        Buffer.add_string c.buf (body ());
        line c "}"
      end
      else begin
        line c "loop {";
        Buffer.add_string c.buf before;
        c.ind <- c.ind + 1;
        line c (Printf.sprintf "if !%s { break }" (paren 9 t));
        c.ind <- c.ind - 1;
        Buffer.add_string c.buf (body ());
        line c "}"
      end
  | For (v, lo, hi, up, b) ->
      c.flush c e.loc;
      let a = value c I lo in
      (* The start comes first. Below, what the end needs before the loop stands in front of it. *)
      let a = if simple lo || Analyze.any_order lo hi then a else (let t = temp c in line c (Printf.sprintf "let %s: i64 = %s" t (fst a)); t, 10) in
      let z = value c I hi in
      v.bits <- min 63 (max (bits lo) (bits hi));
      let scope = c.scope in
      let n = declare c v (fun w -> occurs w b) in
      if up then begin
        let literal e = match e.d with Int _ | Char _ -> true | _ -> false in
        line c (Printf.sprintf "for %s%s in %s..=%s {" n (if literal lo && literal hi then ": i64" else "") (paren 3 a) (paren 3 z));
        c.ind <- c.ind + 1; stmt c b; c.ind <- c.ind - 1;
        line c "}"
      end
      else begin
        let t = temp c in
        line c (Printf.sprintf "let %s: i64 = %s" t (fst z));
        line c (Printf.sprintf "loop (%s: i64 = %s) {" n (fst a));
        c.ind <- c.ind + 1;
        line c (Printf.sprintf "if %s < %s { break }" n t);
        stmt c b;
        c.wraps <- true;
        line c (Printf.sprintf "continue(%s - 1)" n);
        c.ind <- c.ind - 1;
        line c "}"
      end;
      c.scope <- scope
  | Assign (v, a) ->
      c.flush c e.loc;
      let t = value c v.vrepr a in
      let t = match Hashtbl.find_opt c.slots v.vid with Some k when rooted c v -> paren 10 t ^ Printf.sprintf ".keep(vm, %s)" (let s = { c with depth = k } in sp s) | _ -> fst t in
      if rooted c v then c.wraps <- true;
      line c (Check.tag e (Printf.sprintf "%s = %s" (name c v) t))
  | SetGlob (g, a) ->
      c.flush c e.loc;
      let t = value c V a in
      line c (Check.tag e (Printf.sprintf "vm.set_global(%d, %s)" g.gslot (fst t)))
  | Trap s -> line c (Printf.sprintf "let _ = V.trap(%S)" s)
  | _ ->
      c.flush c e.loc;
      let s, _ = value c e.r e in
      if Analyze.droppable e then Check.excuse_unused e else if s <> "" then line c (if e.r = U then s else "let _ = " ^ s));
  c.depth <- d

(* ---------------------------------------------------------------- functions *)

(** Which parameters get other values when the function starts again. *)
let varying f =
  let r = Array.make (List.length f.params) false in
  let rec go e =
    match e.d with
    | Call (g, l) when g == f -> List.iteri (fun i a -> match a.d with Var v when v == List.nth f.params i -> () | _ -> r.(i) <- true) l
    | Let (_, _, b) | Seq (_, b) | LetFun (_, b) | Try (_, _, b) -> go b
    | If (_, a, b) -> go a; go b
    | Cases l -> List.iter step l
    | _ -> ()
  and step = function
    | Done e -> go e
    | When (_, l) | Attempt (_, _, _, l) -> List.iter step l
    | Switch (_, arms, _) -> List.iter (fun (_, l) -> List.iter step l) arms
    | Bind _ -> ()
  in
  go f.body;
  if Array.exists Fun.id r then Array.to_list r else List.map (fun _ -> true) f.params

(** The text of a function. *)
let func ~space ~flush ?(public = true) f =
  let c =
    { f; space; buf = Buffer.create 1000; ind = 1; names = Hashtbl.create 20; scope = []; slots = Hashtbl.create 10; depth = 0; deepest = 0; temps = 0; wraps = false; varying = []; last = None; flush }
  in
  let used _ = true in
  let ps = List.filter (fun v -> v.vrepr <> U) f.params in
  List.iter (fun v -> if v.vrepr = U then Hashtbl.replace c.names v.vid "UNIT") f.params;
  let text = List.map (fun v -> let n = declare c v used in Printf.sprintf "%s: %s" n (type_name v.vrepr)) (ps @ f.free) in
  let text = text @ (if f.feff.vm then [ "vm: VM" ] else []) @ if f.feff.gc then [ "sp: u64" ] else [] in
  if f.loops then c.varying <- varying f;
  if f.deep && f.feff.gc then line c (if f.feff.fail then "vm.deep(sp)?" else "vm.deeper(sp)");
  let varies v = f.loops && (let rec go l m = match l, m with p :: _, b :: _ when p == v -> b | _ :: l, _ :: m -> go l m | _ -> false in go f.params c.varying) in
  let root c v = if rooted c v then begin line c (Printf.sprintf "vm.root(%s, %s)" (sp c) (name c v)); c.depth <- c.depth + 1 end in
  List.iter (fun v -> if not (varies v) then root c v) (ps @ f.free);
  (* The stack of roots shows how deep the program is, so everything that can go deeper has at least one. *)
  if f.feff.gc && (f.deep || Analyze.waits f) && not (List.exists (rooted c) (ps @ f.free)) then begin
    line c (Printf.sprintf "vm.root(%s, UNIT)" (sp c));
    c.depth <- c.depth + 1
  end;
  if f.loops then begin
    let l = List.filter varies ps in
    let (), s = capture c (fun c ->
      c.ind <- c.ind + 1;
      List.iter (root c) l;
      block c { exit = Return; tail = true; leave = true } f.ret f.body;
      c.ind <- c.ind - 1)
    in
    (* Blood wants to see a way out of a loop. *)
    let endless = List.length (Text.split_word "return" s) = 1 in
    line c (Printf.sprintf "loop (%s) {" (String.concat ", " (List.map (fun v -> Printf.sprintf "%s: %s = %s" (name c v) (type_name v.vrepr) (name c v)) l)));
    if endless then line c ("    " ^ way_out "return" f.ret);
    Buffer.add_string c.buf s;
    line c "}"
  end
  else block c { exit = Fall; tail = true; leave = true } f.ret f.body;
  let head =
    Printf.sprintf "%s%sfn %s(%s)%s%s%s {\n" (if c.wraps then "@overflow(wrap) " else "") (if public then "pub " else "") f.fname (String.concat ", " text)
      (if f.ret = U then "" else " -> " ^ type_name f.ret)
      (if f.feff.os then " needs { Os }" else "")
      (if f.feff.fail then " fails { Ex }" else "")
  in
  head ^ Buffer.contents c.buf ^ "}\n"

(** The function that does the calls for a group. *)
let finish_text ~space (g : group) =
  ignore space;
  let f = List.hd g.members in
  let short (f : fn) = last_part f.fname in
  let from r s = match r with V -> s | I -> s ^ ".i()" | B -> s ^ ".b()" | F | U -> failwith (f.fname ^ ": a number that is not in a word") in
  let b = Buffer.create 1000 in
  Printf.bprintf b "/// %s call each other as the last thing they do, as often as it takes. OCaml jumps then. Here they say what comes next, and this does it.\n" (match List.rev_map short g.members with x :: l -> String.concat ", " (List.rev l) ^ " and " ^ x | [] -> "");
  Printf.bprintf b "pub fn %s(x: V, vm: VM, sp: u64) -> V%s%s {\n    loop (x: V = x) {\n        if x != NEXT { return x }\n        continue(match vm.what_next() {\n" g.finish (if f.feff.os then " needs { Os }" else "") (if f.feff.fail then " fails { Ex }" else "");
  let n = List.length g.members in
  List.iteri
    (fun i (f : fn) ->
      let args = List.mapi (fun i (p : var) -> from p.vrepr (Printf.sprintf "vm.given(%d)" i)) (List.filter (fun (p : var) -> p.vrepr <> U) f.params @ f.free) in
      Printf.bprintf b "            %s => %s(%s, vm, sp)%s\n" (if i = n - 1 then "_" else string_of_int i) (short f) (String.concat ", " args) (if f.feff.fail then "?" else ""))
    g.members;
  Printf.bprintf b "        })\n    }\n}\n";
  Buffer.contents b

let no_fn =
  { fid = 0; funit = ""; fmod = ""; fname = ""; params = []; body = Ir.unit_; ret = U; free = []; feff = pure; tupled = 0; cvar = var "x" V; valued = false; code = -1;
    floc = Location.none; ftype = ""; stub = false; live = true; named = false; loops = false; deep = false; rooted = Hashtbl.create 1; group = None }

(** For text outside of functions. *)
let nowhere () =
  { f = no_fn; space = ""; buf = Buffer.create 10; ind = 0; names = Hashtbl.create 1; scope = []; slots = Hashtbl.create 1; depth = 0; deepest = 0; temps = 0; wraps = false; varying = []; last = None; flush = (fun _ _ -> ()) }
