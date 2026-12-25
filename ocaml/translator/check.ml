(* Nothing may be lost on the way. An expression whose value nobody uses can still raise an exception, print or change something, so
   each one is followed from the typed tree of the OCaml compiler to the text:

   - Every expression and every pattern of the typed tree gets a number as soon as the tree was read from its file, before anything
     else happens, see [number]. [Lower] must have looked at all of them. It says so where it translates one, not earlier. What it
     leaves out on purpose has a reason, see [leave].
   - Everything in the typed tree that can raise, catch, call or change something must have become something of the same kind that
     stands at the same place, see [wanted].
   - Every node that [Lower] makes has a number too. All of them must be in some function, see [made_nowhere].
   - The number of a node goes into the text in front of what the node becomes, and is taken out again when the text is written. All
     of them must have arrived there, unless something said why not, see [excuse].

   If not, the translator stops. *)

open Ir

(* ---------------------------------------------------------------- the typed tree *)

let mark = "stla number"
let numbers = ref 0

(** Puts a number on each expression and each pattern. *)
let number tree =
  let open Tast_mapper in
  let next () =
    incr numbers;
    { Parsetree.attr_name = Location.mknoloc mark; attr_payload = PStr []; attr_loc = { Location.none with loc_start = { Lexing.dummy_pos with pos_cnum = !numbers } } }
  in
  let expr it e = let e = default.expr it e in { e with Typedtree.exp_attributes = next () :: e.exp_attributes } in
  let pat it p = let p = default.pat it p in { p with Typedtree.pat_attributes = next () :: p.Typedtree.pat_attributes } in
  let it = { default with expr; pat } in
  it.structure it tree

let numbered = function Cmt_format.Implementation s -> Cmt_format.Implementation (number s) | t -> t

let number_in (l : Typedtree.attributes) = match l with a :: _ when a.attr_name.txt = mark -> a.attr_loc.loc_start.pos_cnum | _ -> 0
let number_of (e : Typedtree.expression) = number_in e.exp_attributes
let () = Compiler.number := number_of

(** Numbers of the expressions and patterns that [Lower] looked at, or knows to be left out. *)
let seen : (int, unit) Hashtbl.t = Hashtbl.create 100000

(** The nodes that an expression became. There is more than one if it is needed in more than one place. *)
let became : (int, exp) Hashtbl.t = Hashtbl.create 100000
let becomes e (x : exp) = Hashtbl.replace seen (number_of e) (); Hashtbl.add became (number_of e) x

(** Why an expression has no node of its own. What is in it is looked at on its own. *)
let explained : (int, string) Hashtbl.t = Hashtbl.create 10000
let explain why e = Hashtbl.replace seen (number_of e) (); Hashtbl.replace explained (number_of e) why

(** The test that this pattern makes was written, or the variable that it has got its value. Its parts say so themselves. *)
let see_pat (type k) (p : k Typedtree.general_pattern) = if not !Probe.on then Hashtbl.replace seen (number_in p.pat_attributes) ()

(** An expression or a pattern, and all in it. *)
type each = { pattern : 'k. 'k Typedtree.general_pattern -> unit }

let iter_typed ?(each = { pattern = ignore }) f =
  let expr it e = f e; Tast_iterator.default_iterator.expr it e in
  let pat (type k) it (p : k Typedtree.general_pattern) = each.pattern p; Tast_iterator.default_iterator.pat it p in
  { Tast_iterator.default_iterator with expr; pat }

(** The same for a pattern and all of its parts. *)
let see_all p = let it = iter_typed ~each:{ pattern = see_pat } ignore in it.pat it p

let place (l : Location.t) = Printf.sprintf "%s:%d:%d" l.loc_start.pos_fname l.loc_start.pos_lnum (l.loc_start.pos_cnum - l.loc_start.pos_bol)
let complaints = ref []
let complain fmt = Printf.ksprintf (fun s -> complaints := s :: !complaints) fmt

let shape (e : Typedtree.expression) =
  match e.exp_desc with
  | Texp_ident (p, _, _) -> "the name " ^ Path.name p
  | Texp_constant (Const_string (s, _, _)) -> Printf.sprintf "the text %S" s
  | Texp_constant _ -> "a constant" | Texp_let _ -> "let" | Texp_function _ -> "a function"
  | Texp_apply ({ exp_desc = Texp_ident (p, _, _); _ }, _) -> "a call of " ^ Path.name p
  | Texp_apply _ -> "a call" | Texp_match _ -> "match" | Texp_try _ -> "try" | Texp_tuple _ -> "a tuple"
  | Texp_construct (_, c, _) -> "the constructor " ^ c.cstr_name
  | Texp_variant _ -> "a variant" | Texp_record _ -> "a record" | Texp_field _ -> "a field" | Texp_setfield _ -> "a field that is set"
  | Texp_array _ -> "an array" | Texp_ifthenelse _ -> "if" | Texp_sequence _ -> "a sequence" | Texp_while _ -> "while" | Texp_for _ -> "for"
  | Texp_send _ -> "a method" | Texp_new _ -> "new" | Texp_assert _ -> "assert" | Texp_lazy _ -> "lazy" | Texp_object _ -> "an object"
  | _ -> "an expression"

(** What is left out on purpose, and why. *)
let left : (int, string) Hashtbl.t = Hashtbl.create 100

let leaving why = iter_typed ~each:{ pattern = see_pat } (fun e -> Hashtbl.replace seen (number_of e) (); Hashtbl.replace left (number_of e) why)
let never_reached = leaving "are in cases that are never reached"

(** A definition that [programs.txt] says to leave out, with all in it. *)
let leave item = let it = leaving "are in tests inside of the source, which only a test program runs" in it.structure_item it item

(** A pattern that no value comes to, since the one before it always fits. *)
let leave_pat p = never_reached.pat never_reached p

(** What an expression must become, and where that has to stand in the source. *)
let trees : Typedtree.structure list ref = ref []

type wanted = Exception | Handler | Assignment | Doing  (** a call or an operation *)

(** Whether the native compiler passes the parts of a tuple one by one. If they do not fit, it names the place of the whole function
    then, and not the one of the cases or of the parameter, see [transl_tupled_function] in translcore.ml. The function of a method
    gets the object too, so it is another case. *)
let takes_tuple ps (body : Typedtree.function_body) =
  let open Typedtree in
  match ps, body with
  | [], Tfunction_cases { cases = { c_lhs = { pat_desc = Tpat_tuple _; _ }; _ } :: _ as cases; _ } -> List.for_all (fun c -> match c.c_lhs.pat_desc with Tpat_tuple _ | Tpat_any -> true | _ -> false) cases
  | [ { fp_kind = Tparam_pat { pat_desc = Tpat_tuple _; _ }; _ } ], Tfunction_body _ -> true
  | _ -> false

(** Primitives that are constants of the system. *)
let fixed = Hashtbl.of_seq (List.to_seq (List.map (fun n -> n, ()) [ "%big_endian"; "%backend_type"; "%word_size"; "%int_size"; "%max_wosize"; "%ostype_unix"; "%ostype_win32"; "%ostype_cygwin" ]))

let wanted ?(in_left = false) f =
  let open Typedtree in
  let with_arguments = Hashtbl.create 1000 and in_methods = Hashtbl.create 100 in
  let rec fits : type k. k general_pattern -> bool =
   fun p ->
    match p.pat_desc with
    | Tpat_any | Tpat_var _ | Tpat_lazy _ -> (match p.pat_desc with Tpat_lazy p -> fits p | _ -> true)
    | Tpat_alias (p, _, _, _, _) -> fits p
    | Tpat_tuple l -> List.for_all (fun (_, p) -> fits p) l
    | Tpat_record (l, _) -> List.for_all (fun (_, _, p) -> fits p) l
    | Tpat_construct (_, c, l, _) -> c.cstr_consts + c.cstr_nonconsts = 1 && (match c.cstr_tag with Cstr_extension _ -> false | _ -> true) && List.for_all fits l
    | Tpat_or (a, b, _) -> fits a || fits b
    | _ -> false
  in
  let expr it (e : expression) =
    let is_left = Hashtbl.mem left (number_of e) in
    if is_left <> in_left then (if in_left then Tast_iterator.default_iterator.expr it e)
    else begin
      (match e.exp_desc with
      | Texp_assert (_, l) -> f "assert" Exception l
      | Texp_try _ -> f "try" Handler e.exp_loc
      | Texp_match (a, cases, _, partial) ->
          if partial = Partial then f "match that is not complete" Exception e.exp_loc;
          if List.exists (fun c -> snd (split_pattern c.c_lhs) <> None) cases then f "match with an exception" Handler a.exp_loc
      | Texp_function (ps, body) ->
          (match ps, body with
          | [ { fp_param; _ } ], Tfunction_body b when String.starts_with ~prefix:"self-" (Ident.name fp_param) -> Hashtbl.replace in_methods (number_of b) ()
          | _ -> ());
          let at loc = if takes_tuple ps body && not (Hashtbl.mem in_methods (number_of e)) then e.exp_loc else loc in
          List.iter (fun p -> if p.fp_partial = Partial then f "parameter that does not always fit" Exception (at p.fp_loc)) ps;
          (match body with Tfunction_cases { partial = Partial; loc; _ } -> f "function that is not complete" Exception (at loc) | _ -> ())
      | Texp_letop { partial = Partial; body; _ } -> f "let with an operator that does not always fit" Exception body.c_rhs.exp_loc
      | Texp_apply ({ exp_desc = Texp_ident (_, _, { val_kind = Val_prim { prim_name = "%raise" | "%reraise" | "%raise_notrace"; _ }; _ }); _ }, [ _ ]) -> f "raise" Exception e.exp_loc
      | Texp_apply ({ exp_desc = Texp_ident (_, _, { val_kind = Val_prim p; _ }); _ }, l) when List.length l >= p.prim_arity && List.for_all (function _, Arg _ -> true | _ -> false) l -> (
          match p.prim_name with
          | "%setfield0" | "%setfield1" | "%incr" | "%decr" -> f "assignment" Assignment e.exp_loc
          | "%array_safe_set" | "%array_unsafe_set" | "%bytes_safe_set" | "%bytes_unsafe_set" | "%floatarray_safe_set" | "%floatarray_unsafe_set" -> f "assignment to a part of an array" Assignment e.exp_loc
          (* These are nothing more than their argument, or a condition. *)
          | "%identity" | "%opaque" | "%ignore" | "%bytes_to_string" | "%bytes_of_string" | "%makemutable" | "%sequand" | "%sequor" | "%field0" -> ()
          | "%raise_with_backtrace" -> f "raise" Exception e.exp_loc
          | n when n.[0] = '%' && Hashtbl.mem fixed n -> ()
          | "%equal" | "%notequal" when (match l with [ _; _, Arg { exp_desc = Texp_construct (_, { cstr_name = "true" | "false"; _ }, _); _ } ] -> true | _ -> false) -> ()
          | n -> f (if n.[0] = '%' then "operation" else "call of a C function") Doing e.exp_loc)
      | Texp_apply ({ exp_desc = (Texp_send _ | Texp_new _) as d; _ } as m, l) when List.for_all (function _, Arg _ -> true | _ -> false) l ->
          (* One call for both. *)
          Hashtbl.replace with_arguments (number_of m) ();
          f (match d with Texp_new _ -> "new object" | _ -> "method") Doing e.exp_loc
      | Texp_apply _ -> f "call" Doing e.exp_loc
      | Texp_setfield _ | Texp_setinstvar _ -> f "assignment" Assignment e.exp_loc
      | Texp_send _ -> if not (Hashtbl.mem with_arguments (number_of e)) then f "method" Doing e.exp_loc
      | Texp_new _ -> if not (Hashtbl.mem with_arguments (number_of e)) then f "new object" Doing e.exp_loc
      | _ -> ());
      Tast_iterator.default_iterator.expr it e
    end
  in
  let value_binding it b =
    if (not in_left) && not (fits b.vb_pat) then f "let that does not always fit" Exception b.vb_pat.pat_loc;
    Tast_iterator.default_iterator.value_binding it b
  in
  { Tast_iterator.default_iterator with expr; value_binding }

(** Cases of a match that cannot be reached need not be looked at. The compiler decides which these are. *)
let unreachable tree =
  let open Typedtree in
  let redundant = ref [] and parts = ref [] in
  let useless (cases : (value general_pattern * bool) list) =
    let whole = { Tast_mapper.default with env = (fun _ e -> Load.env e) } in
    let cases = List.map (fun (p, g) -> whole.pat whole p, g) cases in
    redundant := [];
    parts := [];
    (try Parmatch.check_unused (fun _ p -> Some p) (List.map (fun (pattern, has_guard) -> { Parmatch.pattern; has_guard; needs_refute = false }) cases) with _ -> ());
    let l = !redundant in
    fun (p : value general_pattern) -> List.mem p.pat_loc l
  in
  let leave_case c = never_reached.case never_reached c in
  (* Alternatives that no value comes to, since those before them take it. *)
  let leave_parts (p : value general_pattern) =
    let l = !parts in
    let pat (type k) it (q : k general_pattern) = if List.mem q.pat_loc l then never_reached.pat never_reached q else Tast_iterator.default_iterator.pat it q in
    let it = { Tast_iterator.default_iterator with pat } in
    it.pat it p
  in
  let overlooked (p : value general_pattern) =
    let found = ref false in
    let it = iter_typed ~each:{ pattern = (fun q -> if not (Hashtbl.mem seen (number_in q.pat_attributes)) then found := true) } ignore in
    it.pat it p;
    !found
  in
  let missed c = not (Hashtbl.mem seen (number_of c.c_rhs)) || Option.fold ~none:false ~some:(fun g -> not (Hashtbl.mem seen (number_of g))) c.c_guard in
  let missed c = missed c || overlooked c.c_lhs in
  let values cases = if List.exists missed cases then begin
    let useless = useless (List.map (fun c -> c.c_lhs, c.c_guard <> None) cases) in
    List.iter (fun c -> if missed c then if useless c.c_lhs then leave_case c else leave_parts c.c_lhs) cases end
  in
  let expr it (e : expression) =
    (match e.exp_desc with
    | Texp_match (_, cases, _, _) when List.exists (fun c -> let v, x = split_pattern c.c_lhs in missed { c with c_lhs = (match v, x with Some p, _ | None, Some p -> p | None, None -> assert false) } || Option.fold ~none:false ~some:overlooked x) cases ->
        let part f = List.filter_map (fun c -> Option.map (fun p -> p, c.c_guard <> None) (f (split_pattern c.c_lhs))) cases in
        let value = useless (part fst) in
        List.iter (fun c -> Option.iter leave_parts (fst (split_pattern c.c_lhs))) cases;
        let exn = useless (part snd) in
        List.iter (fun c -> Option.iter leave_parts (snd (split_pattern c.c_lhs))) cases;
        List.iter
          (fun c ->
            let v, x = split_pattern c.c_lhs in
            let missed = not (Hashtbl.mem seen (number_of c.c_rhs)) || Option.fold ~none:false ~some:(fun g -> not (Hashtbl.mem seen (number_of g))) c.c_guard || Option.fold ~none:false ~some:overlooked v || Option.fold ~none:false ~some:overlooked x in
            if missed && Option.fold ~none:true ~some:value v && Option.fold ~none:true ~some:exn x then leave_case c)
          cases
    | Texp_try (_, cases, _) -> values cases
    | Texp_function (_, Tfunction_cases { cases; _ }) -> values cases
    | _ -> ());
    Tast_iterator.default_iterator.expr it e
  in
  let old = !Location.warning_reporter in
  Location.warning_reporter := (fun loc w -> (match w with Warnings.Redundant_case -> redundant := loc :: !redundant | Warnings.Redundant_subpat -> parts := loc :: !parts | _ -> ()); None);
  ignore (Warnings.parse_options false "+11+12");
  let it = { Tast_iterator.default_iterator with expr } in
  it.structure it tree;
  Location.warning_reporter := old

(** What there is in the typed trees, by kind. *)
let kinds : (string, int) Hashtbl.t = Hashtbl.create 20
let count k = Hashtbl.replace kinds k (1 + try Hashtbl.find kinds k with Not_found -> 0)

let kind_of (e : Typedtree.expression) =
  match e.exp_desc with
  | Texp_apply ({ exp_desc = Texp_ident (_, _, { val_kind = Val_prim { prim_name = "%raise" | "%reraise" | "%raise_notrace"; _ }; _ }); _ }, _) | Texp_assert _ -> "raise or assert"
  | Texp_apply ({ exp_desc = Texp_ident (_, _, { val_kind = Val_prim { prim_name = "%setfield0" | "%incr" | "%decr"; _ }; _ }); _ }, _) | Texp_setfield _ | Texp_setinstvar _ -> "assignment"
  | Texp_apply _ | Texp_send _ | Texp_new _ -> "application" | Texp_try _ -> "try" | Texp_match _ -> "match" | Texp_constant _ -> "constant" | Texp_ident _ -> "name" | Texp_function _ -> "function"
  | Texp_let _ | Texp_sequence _ | Texp_ifthenelse _ | Texp_while _ | Texp_for _ -> "let, if, loop, sequence"
  | Texp_tuple _ | Texp_construct _ | Texp_variant _ | Texp_record _ | Texp_array _ -> "construction" | _ -> "other expression"

let what_pattern (type k) (p : k Typedtree.general_pattern) =
  match p.pat_desc with
  | Tpat_any -> "a pattern that says nothing" | Tpat_var (id, _, _) -> "the variable " ^ Ident.name id | Tpat_alias (_, id, _, _, _) -> "the alias " ^ Ident.name id | Tpat_constant _ -> "a constant in a pattern"
  | Tpat_construct (_, c, _, _) -> "a pattern with " ^ c.cstr_name | Tpat_or _ -> "an or-pattern" | _ -> "a pattern"

(** To be called when all of a unit was lowered. *)
let looked_at tree =
  trees := tree :: !trees;
  unreachable tree;
  let pattern (type k) (p : k Typedtree.general_pattern) =
    match p.pat_desc with
    (* These only say whether a pattern is for values or for exceptions. *)
    | Tpat_value _ | Tpat_exception _ | Tpat_or ({ pat_desc = Tpat_value _ | Tpat_exception _; _ }, _, _) -> count "mark of a pattern, for values or for exceptions"
    | _ -> count "pattern"; if not (Hashtbl.mem seen (number_in p.pat_attributes)) then complain "%s: nobody looked at %s" (place p.pat_loc) (what_pattern p)
  in
  let it = iter_typed ~each:{ pattern } (fun e -> count (kind_of e); if not (Hashtbl.mem seen (number_of e)) then complain "%s: nobody looked at %s" (place e.exp_loc) (shape e)) in
  it.structure it tree

(* ---------------------------------------------------------------- the inner tree *)

let kind e =
  match e.d with
  | Op (o, _) -> Some o.name
  | Block _ -> Some "a block" | List _ -> Some "a list" | Test _ -> Some "a test"
  | Int _ | Char _ | Float _ | Const _ | Bool _ -> Some "a constant" | Var v -> Some ("the variable " ^ v.vname) | Glob g -> Some ("the global " ^ g.gname) | FnVal f -> Some ("the function " ^ f.fname)
  | Call (f, _) -> Some ("the call of " ^ f.fname)
  | Apply _ -> Some "a call"
  | Send (_, m, _) -> Some ("the method " ^ m)
  | Raise _ -> Some "an exception"
  | Assign (v, _) -> Some ("the assignment to " ^ v.vname)
  | SetGlob _ | SetIvar _ -> Some "an assignment"
  | _ -> None

(** Whether it can do more than make a value. *)
let does e = match e.d with Op (o, _) -> o.oeff.fail || o.oeff.wr || o.oeff.os | Block _ | List _ | Test _ | Int _ | Char _ | Float _ | Const _ | Bool _ | Var _ | Glob _ | FnVal _ -> false | _ -> true
let makes : (string, unit) Hashtbl.t = Hashtbl.create 100000

(** All nodes: the number, what it is, where it stands, and the function it is in. *)
let all : (string, string * Location.t * fn) Hashtbl.t = Hashtbl.create 100000

(** Numbers for which something said why they do not arrive. *)
let excused : (string, string) Hashtbl.t = Hashtbl.create 1000
let excuses : (string, int) Hashtbl.t = Hashtbl.create 10

let key e = string_of_int e.n
let handler_key (x : var) = "h" ^ string_of_int x.vid

let iter f e =
  ignore
    (map
       (fun e ->
         (* A literal with a type is the same node, see [Analyze.with_type]. *)
         (match e.d with Named (_, x) when x.n = e.n -> Option.iter (fun k -> f (key x) k x.loc) (kind x) | _ -> ());
         (match kind e with Some k -> (if not (does e) then Hashtbl.replace makes (key e) ()); f (key e) k e.loc | None -> ());
         (match e.d with
         | Try (_, x, _) -> f (handler_key x) "a handler" e.loc
         | Cases l -> List.iter (function Attempt (_, a, x, _) -> f (handler_key x) "a handler" a.loc | _ -> ()) l
         | _ -> ());
         e)
       e)

(** Where a node stands, from its first to its last character: an expression and its first part begin at the same place. *)
let span (l : Location.t) = place l ^ "-" ^ string_of_int l.loc_end.pos_cnum

let excused_at : (string, exp) Hashtbl.t = Hashtbl.create 1000
let excuse why e =
  iter (fun k _ _ -> Hashtbl.replace excused k why) e;
  ignore (map (fun e -> Hashtbl.replace excused (key e) why; Hashtbl.add excused_at (span e.loc) e; e) e)

(* A reason is not believed. What it says is looked at again, by rules that share nothing with those that led to it. *)

(** For a value that nobody uses: nothing in it may be able to do something. *)
let excuse_unused ?(why = "make a value that nobody uses") e =
  let harmful e = match e.d with While _ | For _ | Trap _ | StandIn _ | Methods _ | Object _ -> true | _ -> kind e <> None && does e in
  ignore (map (fun x -> if harmful x then complain "%s: %s was thrown away, although it can do something" (place x.loc) (Option.value ~default:"something" (kind x)); x) e);
  excuse why e

let () = dropped := fun e -> excuse_unused e

(** Whether an expression can come back with a value: there is a way through it on which nothing raises. Steps can give a value, or
    be gone through to their end. *)
let rec comes_back e =
  match e.d with
  | Raise _ | Trap _ -> false
  | If (c, a, b) -> comes_back c && (comes_back a || comes_back b)
  | Try (a, _, b) -> comes_back a || comes_back b
  | And (a, _) | Or (a, _) | While (a, _) -> comes_back a
  | For (_, a, b, _, _) -> comes_back a && comes_back b
  | Cases l -> let gives, through = ways l in gives || through
  | Let (_, a, b) | Seq (a, b) | SetIvar (a, _, b) -> comes_back a && comes_back b
  | LetFun (_, a) | Conv a | Assign (_, a) | SetGlob (_, a) | Test (a, _) | Object (a, _) | Ivar (a, _) -> comes_back a
  | Op (_, l) | Call (_, l) | Block (_, _, l) -> List.for_all comes_back l
  | Apply (f, l) | Send (f, _, l) | List (l, f) -> List.for_all comes_back (f :: l)
  | Var _ | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Named _ | Glob _ | FnVal _ | StandIn _ | Methods _ -> true

and ways = function
  | [] -> false, true
  | s :: l -> (
      let either (a, b) (c, d) = a || c, b || d in
      let on (gives, through) = if through then let g, t = ways l in gives || g, t else gives, false in
      match s with
      | Done e -> comes_back e, false
      | Bind (_, a) -> if comes_back a then ways l else false, false
      | When (c, a) -> if comes_back c then on (either (ways a) (false, true)) else false, false
      | Switch (e, arms, complete) -> if comes_back e then on (List.fold_left (fun r (_, a) -> either r (ways a)) (false, not complete) arms) else false, false
      | Attempt (_, e, _, h) -> either (ways h) (if comes_back e then ways l else false, false))

(** For what stands behind an expression that never comes back. *)
let excuse_behind a rest =
  if comes_back a then complain "%s: something behind this was thrown away, although it can come back" (place a.loc);
  List.iter (excuse "stand behind something that always raises") rest

(** For steps that stand behind others. *)
let excuse_steps before rest =
  if snd (ways before) then complain "steps were thrown away, although one can get there";
  excuse "stand behind the end of a match" (mk U (Cases rest))

let unused = "make a value that nobody uses"

let excuse_node why e = Hashtbl.replace excused (key e) why
let excuse_handler why x = Hashtbl.replace excused (handler_key x) why

(** The numbers of all nodes that are in some function, also of those that only hold others. *)
let nodes : (int, unit) Hashtbl.t = Hashtbl.create 100000
let note e = ignore (map (fun e -> Hashtbl.replace nodes e.n (); e) e)

(** The nodes that put a value into a block, as they come from [Lower]. *)
let fillings : (string, exp) Hashtbl.t = Hashtbl.create 100
let target e = match e.d with Var v -> Printf.sprintf "the variable %s (%d)" v.vname v.vid | Glob g -> "the global " ^ g.gunit ^ "." ^ g.gname | _ -> "an expression"
let filling e = (match e.d with Op ({ name = "update"; _ }, at :: _) -> Hashtbl.add fillings (target at) e | _ -> ()); e

(** All functions as they come from [Lower]. *)
let start fs = List.iter (fun f -> note f.body; ignore (map filling f.body); iter (fun k what loc -> Hashtbl.replace all k (what, loc, f)) f.body) fs

(** Nodes that [Lower] made: they must be in some function, or be the value of a constant of a module. *)
let made_nowhere constants =
  let there = Hashtbl.create 100000 in
  List.iter (iter (fun k what loc -> Hashtbl.replace excused k "are constants of a module"; Hashtbl.replace there (what, place loc) ())) constants;
  Hashtbl.iter (fun _ (what, loc, _) -> Hashtbl.replace there (what, place loc) ()) all;
  Hashtbl.iter
    (fun n (e : exp) ->
      let k = string_of_int n in
      match kind e with
      (* What does something must be there itself. The rest only reads: [Lower] makes tests and parts of a value for a try as well,
         so for those it is enough that there is one like it at the same place. *)
      | Some what when not (Hashtbl.mem all k || Hashtbl.mem excused k || ((not (does e)) && (e.loc == Location.none || Hashtbl.mem there (what, place e.loc)))) ->
          complain "%s: %s was made, but is nowhere" (place e.loc) what
      | _ -> ())
    made

(** Each expression of the typed trees became a node that is in some function, or something said why not. *)
let reasons : (string, int) Hashtbl.t = Hashtbl.create 20

let compare_nodes constants =
  List.iter note constants;
  let add why = Hashtbl.replace reasons why (1 + try Hashtbl.find reasons why with Not_found -> 0) in
  let one (e : Typedtree.expression) =
    let n = number_of e in
    let l = Hashtbl.find_all became n in
    if List.exists (fun (x : exp) -> Hashtbl.mem nodes x.n) l then add "became nodes"
    else
      match Hashtbl.find_opt explained n, List.find_map (fun x -> Hashtbl.find_opt excused (key x)) l, Hashtbl.find_opt left n with
      | Some why, _, _ | None, Some why, _ | None, None, Some why -> add why
      | None, None, None ->
          if l <> [] && List.for_all (fun (x : exp) -> x.d = Unit) l then add "say ()"
          else complain "%s: what became of %s is nowhere" (place e.exp_loc) (shape e)
  in
  let it = iter_typed one in
  List.iter (fun t -> it.structure it t) !trees

(** What the source has and the inner tree must have too, by kind. *)
let counts : (string, int) Hashtbl.t = Hashtbl.create 10
let left_counts : (string, int) Hashtbl.t = Hashtbl.create 20

(** What a node is, of what the source can want. *)
let is_a e =
  match e.d with
  | Raise _ -> [ Exception ]
  | Assign _ | SetGlob _ | SetIvar _ -> [ Assignment ]
  | Op (o, _) -> if o.oeff.wr then [ Assignment; Doing ] else [ Doing ]
  | Call _ | Apply _ | Send _ -> [ Doing ]
  | _ -> []

let compare_places fs =
  let there : (wanted * string, int) Hashtbl.t = Hashtbl.create 100000 in
  let add at k = Hashtbl.replace there (k, at) (1 + try Hashtbl.find there (k, at) with Not_found -> 0) in
  let node e =
    List.iter (add (span e.loc)) (is_a e);
    match e.d with
    | Try _ -> add (span e.loc) Handler
    | Cases l -> List.iter (function Attempt (_, a, _, _) -> add (span a.loc) Handler | _ -> ()) l
    | _ -> ()
  in
  List.iter (fun f -> ignore (map (fun e -> node e; e) f.body)) fs;
  Hashtbl.iter (fun _ e -> node e) excused_at;
  (* As many as the source has at this place. *)
  let it =
    wanted (fun what k loc ->
        let n = try Hashtbl.find there (k, span loc) with Not_found -> 0 in
        if n > 0 then begin
          Hashtbl.replace there (k, span loc) (n - 1);
          Hashtbl.replace counts what (1 + try Hashtbl.find counts what with Not_found -> 0)
        end
        else complain "%s: this %s became nothing" (place loc) what)
  in
  List.iter (fun t -> it.structure it t) !trees;
  let it = wanted ~in_left:true (fun what _ _ -> Hashtbl.replace left_counts what (1 + try Hashtbl.find left_counts what with Not_found -> 0)) in
  List.iter (fun t -> it.structure it t) !trees

(* ---------------------------------------------------------------- beside OCaml's own code *)

let stand_ins = ref 0
let texts = ref 0

(** What OCaml's compiler makes in advance for recursive values, by unit. *)
let by_unit : (string * string list) list ref = ref []

(** Tests for the pattern of a `let` that OCaml leaves out, since the type has no value that would not fit. *)
let tested : (string * string, unit) Hashtbl.t = Hashtbl.create 5

(** Units that are the same only without the cases that are never reached. *)
let without_cases = ref 0

(** The texts of all units: a constant of another module can stand here itself. *)
let all_texts : (string, unit) Hashtbl.t ref = ref (Hashtbl.create 1)

(** The numbers of the nodes that a unit became, from the first to the last. *)
let of_unit : (string, int * int) Hashtbl.t = Hashtbl.create 100

(** What a stand-in is called in [Compiler.stand_ins]. *)
let what_stand_in name = function
  | Closure (_, true) -> "a function" | Closure (_, false) -> "" | Computed -> name ^ ": nothing" | (Fields (_, 0) | Numbers 0 | Either 0) -> name ^ ": nothing in it"
  | Fields ((246 | 250), _) -> name ^ ": a lazy value" | Fields (_, n) | Either n -> Printf.sprintf "%s: %d fields" name n | Numbers n -> Printf.sprintf "%s: %d numbers" name n

(** The cases of a unit that are never reached, as OCaml's compiler decides it: the numbers of what they do, and the texts in them.
    Texts in a pattern with an alternative that fits everything say nothing either. *)
let pointless tree =
  let open Typedtree in
  let cases = Hashtbl.create 10 and inside = Hashtbl.create 10 and said = Hashtbl.create 10 in
  let redundant = ref [] in
  let all = iter_typed ~each:{ pattern = (fun (type k) (p : k general_pattern) -> Hashtbl.replace said (Compiler.place_of p.pat_loc) (); match p.pat_desc with Tpat_constant (Const_string (s, _, _)) -> Hashtbl.replace said s () | _ -> ()) }
      (fun e ->
        Hashtbl.replace inside (number_of e) ();
        Hashtbl.replace said (Compiler.place_of e.exp_loc) ();
        match e.exp_desc with Texp_constant (Const_string (s, _, _)) -> Hashtbl.replace said s () | Texp_assert (_, l) | Texp_function (_, Tfunction_cases { loc = l; _ }) -> Hashtbl.replace said (Compiler.place_of l) () | _ -> ()) in
  let useless (l : (value general_pattern * bool) list) =
    let whole = { Tast_mapper.default with env = (fun _ e -> Load.env e) } in
    redundant := [];
    Parmatch.check_unused (fun _ p -> Some p) (List.map (fun (p, has_guard) -> { Parmatch.pattern = whole.pat whole p; has_guard; needs_refute = false }) l);
    let l = !redundant in
    fun (p : value general_pattern) -> List.mem p.pat_loc l
  in
  let leave c = Hashtbl.replace cases (number_of c.c_rhs) (); all.expr all c.c_rhs; Option.iter (all.expr all) c.c_guard; all.pat all c.c_lhs in
  let values l = let useless = useless (List.map (fun c -> c.c_lhs, c.c_guard <> None) l) in List.iter (fun c -> if useless c.c_lhs then leave c) l in
  let expr it (e : expression) =
    (match e.exp_desc with
    | Texp_match (_, l, _, _) ->
        let part f = useless (List.filter_map (fun c -> Option.map (fun p -> p, c.c_guard <> None) (f (split_pattern c.c_lhs))) l) in
        let value = part fst in
        let exn = part snd in
        List.iter (fun c -> let v, x = split_pattern c.c_lhs in if Option.fold ~none:true ~some:value v && Option.fold ~none:true ~some:exn x then leave c) l
    | Texp_try (_, l, _) | Texp_function (_, Tfunction_cases { cases = l; _ }) -> values l
    | _ -> ());
    Tast_iterator.default_iterator.expr it e
  in
  let rec fits_all : type k. k general_pattern -> bool = fun p -> match p.pat_desc with Tpat_any | Tpat_var _ -> true | Tpat_alias (p, _, _, _, _) -> fits_all p | Tpat_or (a, b, _) -> fits_all a || fits_all b | Tpat_value p -> fits_all (p :> value general_pattern) | _ -> false in
  let pat (type k) it (p : k general_pattern) =
    (match p.pat_desc with Tpat_or _ when fits_all p -> all.pat all p | _ -> ());
    Tast_iterator.default_iterator.pat it p
  in
  let old = !Location.warning_reporter in
  Location.warning_reporter := (fun loc w -> (match w with Warnings.Redundant_case -> redundant := loc :: !redundant | _ -> ()); None);
  ignore (Warnings.parse_options false "+11+12");
  let it = { Tast_iterator.default_iterator with expr; pat } in
  it.structure it tree;
  Location.warning_reporter := old;
  cases, inside, said

(** Compares a unit with the code that OCaml's compiler makes of all of it: the blocks that stand for recursive values, how many and of
    which size, and the texts, among them the names of exceptions, functions and places. This knows nothing of the rules in [Lower]. *)
let compare_code ~imports name tree ~literals ~exceptions bodies =
  let classes, labels = Compiler.objects tree and let_patterns = Compiler.let_patterns tree in
  let compare_with (cases, inside, said) =
    let code = Compiler.code ~without:cases ~imports name tree in
    (* What the cases that are never reached became. *)
    let away = Hashtbl.create 10 in
    Hashtbl.iter (fun n () -> List.iter (fun x -> ignore (map (fun e -> Hashtbl.replace away e.n (); e) x)) (Hashtbl.find_all became n)) inside;
    let own = Hashtbl.create 10 and there = Hashtbl.create 100 and wrong = ref [] in
    let say fmt = Printf.ksprintf (fun s -> wrong := s :: !wrong) fmt in
    List.iter (fun s -> Hashtbl.replace there s ()) exceptions;
    let rec text = function
      | Cblock (0, [ Cstr f; Cint line; Cint char ]) when Compiler.is_source f -> Hashtbl.replace there f (); Hashtbl.replace there (Compiler.place_text f line char) ()
      | Cstr s -> Hashtbl.replace there s () | Cblock (_, l) -> List.iter text l | _ -> () in
    let stand_in name s n = if not (Hashtbl.mem away n) then Hashtbl.replace own n (what_stand_in (Names.ident name) s) in
    let rec node e =
      (match e.d with
      | Let (v, { d = StandIn s; n; _ }, _) -> stand_in v.vname s n
      | SetGlob (g, { d = StandIn s; n; _ }) -> let n' = String.rindex g.gname '.' in stand_in (String.sub g.gname (n' + 1) (String.length g.gname - n' - 1)) s n
      | Const c -> text c | Named (_, x) -> look x | Op ({ name = "is"; text; _ }, _) -> Hashtbl.replace there (Hashtbl.find literals text) () | _ -> ());
      e
    and look e = ignore (map node e) in
    List.iter look bodies;
    let own = List.sort compare (Hashtbl.fold (fun _ s l -> if s = "" then l else s :: l) own []) and theirs = Compiler.stand_ins ~classes code in
    if own <> theirs then say "%s: OCaml makes blocks for these recursive values: %s; here they are: %s" name (String.concat ", " theirs) (String.concat ", " own);
    let known = Compiler.texts code in
    (* A text that was translated, but then nobody asked for it: [made_nowhere] wants a reason for that. *)
    let from, until = Hashtbl.find of_unit name in
    let translated s = let found = ref false in for n = from to until do match Hashtbl.find_opt made n with Some { d = Const (Cstr t); _ } when t = s -> found := true | _ -> () done; !found in
    Hashtbl.iter (fun s () -> if not (Hashtbl.mem there s || Hashtbl.mem labels s || Hashtbl.mem said s || translated s) then say "%s: the text %S is in OCaml's code, but not here" name s) (Compiler.texts ~used:true code);
    Hashtbl.iter (fun s () -> if Hashtbl.mem let_patterns s && not (Hashtbl.mem known s) then Hashtbl.replace tested (name, s) () else if not (Hashtbl.mem known s || Hashtbl.mem !all_texts s || Hashtbl.mem said s) then say "%s: the text %S is here, but not in OCaml's code" name s) there;
    if theirs <> [] && not (List.mem_assoc name !by_unit) then by_unit := (name, theirs) :: !by_unit;
    !wrong, List.length theirs, Hashtbl.length known
  in
  let nothing () = Hashtbl.create 1 in
  let wrong, n, k =
    match compare_with (nothing (), nothing (), nothing ()) with
    | [], n, k -> [], n, k
    | first, n, k ->
        let ((cases, _, said) as without) = pointless tree in
        if Hashtbl.length cases + Hashtbl.length said = 0 then first, n, k else (let ((wrong, _, _) as r) = compare_with without in if wrong = [] then incr without_cases; r)
  in
  stand_ins := !stand_ins + n;
  texts := !texts + k;
  List.iter (complain "%s") wrong

(* ---------------------------------------------------------------- the order *)

(* What the parts of an expression do must happen in the order in which OCaml's native compiler does it. The typed tree says which
   parts there are, [sequence] says their order, and the inner tree, when all changes to it are done, says when each of them is
   evaluated. [Emit.operands] looks once more when it writes them. *)

(** The order in which OCaml's native compiler evaluates the [n] operands of a node, counted from 0: from right to left. A method gets
    its object first, and a function that is not known, here the last operand, is evaluated after its arguments. *)
let operands e n =
  let from_right k = List.init (n - k) (fun i -> n - 1 - i) in
  match e.d with Send _ -> 0 :: from_right 1 | Apply _ -> List.tl (from_right 0) @ [ n - 1 ] | _ -> from_right 0

(** For each node: the function, when its evaluation begins and ends, whether something in it can raise or change something, and
    whether something in it reads what can change. *)
let times : (int, int * int * int * bool * bool) Hashtbl.t = Hashtbl.create 100000

let clock = ref 0
let tick () = incr clock; !clock

let in_order e l all = all (List.map (List.nth l) (operands e (List.length l)))

(** Goes through a function in the order in which it runs. *)
let rec visit fid e =
  let from = tick () in
  let one = visit fid in
  let all l = List.fold_left (fun (a, r) e -> let a', r' = one e in a || a', r || r') (false, false) l in
  let acts (x : eff) = x.fail || x.wr || x.os in
  let (a, r), (a', r') =
    match e.d with
    | Var v -> (false, v.vmut), (false, false)
    | Unit | Int _ | Char _ | Bool _ | Float _ | Const _ | Glob _ | FnVal _ | Trap _ | StandIn _ | Named _ -> (false, false), (false, false)
    | Call (f, l) -> (acts f.feff, f.feff.rd), in_order e l all
    | Op (o, l) -> (acts o.oeff, o.oeff.rd), in_order e l all
    | Block (_, _, l) -> (false, false), in_order e l all
    | List (l, x) -> (false, false), in_order e (l @ [ x ]) all
    | Apply (f, l) -> (true, true), in_order e (l @ [ f ]) all
    | Send (o, _, l) -> (true, true), in_order e (o :: l) all
    | SetIvar (x, _, y) -> (true, true), all [ y; x ]
    | Raise x | Assign (_, x) | SetGlob (_, x) -> (true, false), one x
    | Ivar (x, _) -> (false, true), one x
    | Let (_, x, y) | Seq (x, y) | And (x, y) | Or (x, y) | While (x, y) | Try (x, _, y) -> (false, false), all [ x; y ]
    | LetFun (_, x) | Conv x | Test (x, _) | Object (x, _) -> (false, false), one x
    | If (x, y, z) | For (_, x, y, _, z) -> (false, false), all [ x; y; z ]
    | Methods l -> (false, false), all (List.map snd l)
    | Cases l -> (false, false), steps fid l
  in
  let a = a || a' and r = r || r' in
  Hashtbl.add times e.n (fid, from, tick (), a, r);
  a, r

and steps fid l =
  let join (a, r) (a', r') = a || a', r || r' in
  List.fold_left
    (fun x s ->
      join x
        (match s with
        | When (c, l) -> let y = visit fid c in join y (steps fid l)
        | Switch (e, arms, _) -> let y = visit fid e in List.fold_left (fun y (_, l) -> join y (steps fid l)) y arms
        | Attempt (_, e, _, l) -> let y = visit fid e in join y (steps fid l)
        | Bind (_, e) | Done e -> visit fid e))
    (false, false) l

(** The parts of an expression that are evaluated when it is, as lists in which each one comes before all that follow it. With
    [matched] it is a tuple that is matched at once: OCaml evaluates only those from left to right. *)
let sequence ~matched (e : Typedtree.expression) : Typedtree.expression list list =
  match e.exp_desc with
  | Texp_let (Nonrecursive, l, b) -> [ List.map (fun (v : Typedtree.value_binding) -> v.vb_expr) l @ [ b ] ]
  | Texp_let (Recursive, l, b) -> [ (if List.for_all (fun (v : Typedtree.value_binding) -> match v.vb_expr.exp_desc with Texp_function _ -> true | _ -> false) l then [] else List.map (fun (v : Typedtree.value_binding) -> v.vb_expr) (Compiler.order l)) @ [ b ] ]
  | Texp_apply (f, args) when List.for_all (function _, Typedtree.Arg _ -> true | _ -> false) args -> (
      let l = List.filter_map (function _, Typedtree.Arg a -> Some a | _ -> None) args in
      match f.exp_desc with
      | Texp_ident (_, _, { val_kind = Val_prim { prim_name = "%sequand" | "%sequor" | "%revapply"; _ }; _ }) when List.length l = 2 -> [ l ]
      | Texp_send (o, _) -> [ o :: List.rev l ]
      | _ -> [ List.rev l @ [ f ] ])
  | Texp_match (a, cases, _, _) -> List.concat_map (fun (c : Typedtree.computation Typedtree.case) -> [ (a :: Option.to_list c.c_guard) @ [ c.c_rhs ] ]) cases
  | Texp_try (a, cases, _) -> List.map (fun (c : Typedtree.value Typedtree.case) -> (a :: Option.to_list c.c_guard) @ [ c.c_rhs ]) cases
  | Texp_tuple l -> let l = List.map snd l in [ (if matched then l else List.rev l) ]
  | Texp_construct (_, _, l) | Texp_array (_, l) -> [ List.rev l ]
  | Texp_record { fields; extended_expression; _ } ->
      [ Option.to_list extended_expression @ List.rev (List.filter_map (function _, Typedtree.Overridden (_, x) -> Some x | _ -> None) (Array.to_list fields)) ]
  | Texp_setfield (a, _, _, v) -> [ [ v; a ] ]
  | Texp_ifthenelse (c, a, b) -> [ c; a ] :: (match b with Some b -> [ [ c; b ] ] | None -> [])
  | Texp_sequence (a, b) | Texp_while (a, b) -> [ [ a; b ] ]
  | Texp_for (_, _, a, b, _, c) -> [ [ a; b; c ] ]
  | Texp_function (_, Tfunction_cases { cases; _ }) -> List.map (fun (c : Typedtree.value Typedtree.case) -> Option.to_list c.c_guard @ [ c.c_rhs ]) cases
  | Texp_struct_item (i, b) ->
      (* What a module of its own has, then the rest. *)
      let l = ref [] in
      let it = { Tast_iterator.default_iterator with expr = (fun _ x -> l := x :: !l) } in
      it.structure_item it i;
      [ List.rev !l @ [ b ] ]
  | Texp_letop { let_; ands; _ } -> [ List.map (fun (b : Typedtree.binding_op) -> b.bop_exp) (let_ :: ands) ]
  | _ -> []

(** Pairs of parts whose order matters, and the pairs of operands that [Emit] writes. *)
let pairs = ref 0
let written_pairs = ref 0

(** Expressions with several parts for which [sequence] says nothing. *)
let no_order : (string, int) Hashtbl.t = Hashtbl.create 10

let children (e : Typedtree.expression) =
  let l = ref [] in
  let it = { Tast_iterator.default_iterator with expr = (fun _ x -> l := x :: !l) } in
  Tast_iterator.default_iterator.expr it e;
  !l

let order fs =
  List.iter (fun (f : fn) -> ignore (visit f.fid f.body)) fs;
  (* When a part is evaluated inside of a stretch of time. If it has no node of its own, its parts say it. *)
  let rec where ((fid, lo, hi) as at) e =
    match List.concat_map (fun (x : exp) -> List.filter (fun (f, a, b, _, _) -> f = fid && a >= lo && b <= hi) (Hashtbl.find_all times x.n)) (Hashtbl.find_all became (number_of e)) with
    | [] -> List.concat_map (where at) (children e)
    | l -> l
  in
  let matched = Hashtbl.create 1000 in
  let rec anywhere e =
    match List.concat_map (fun (x : exp) -> Hashtbl.find_all times x.n) (Hashtbl.find_all became (number_of e)) with [] -> List.concat_map anywhere (children e) | l -> l
  in
  let rec go at = function
    | a :: rest ->
        let first = where at a in
        List.iter
          (fun b ->
            List.iter
              (fun (_, from, _, acts, reads) ->
                List.iter
                  (fun (_, _, until, acts', reads') ->
                    if (acts && (acts' || reads')) || (reads && acts') then begin
                      incr pairs;
                      if until >= from then complain "%s: %s is evaluated after %s" (place a.Typedtree.exp_loc) (shape a) (shape b)
                    end)
                  first)
              (where at b))
          rest;
        go at rest
    | [] -> ()
  in
  let one (e : Typedtree.expression) =
    (match e.exp_desc with
    | Texp_match (({ exp_desc = Texp_tuple _; _ } as a), cases, _, _) when List.for_all (fun (c : Typedtree.computation Typedtree.case) -> snd (Typedtree.split_pattern c.c_lhs) = None) cases ->
        Hashtbl.replace matched (number_of a) ()
    | _ -> ());
    let own = List.concat_map (fun (x : exp) -> Hashtbl.find_all times x.n) (Hashtbl.find_all became (number_of e)) in
    let l = sequence ~matched:(Hashtbl.mem matched (number_of e)) e in
    if l = [] && List.length (children e) > 1 then begin let k = kind_of e in if Sys.getenv_opt "SHOW_NO_ORDER" <> None then prerr_endline (place e.exp_loc ^ ": " ^ shape e); Hashtbl.replace no_order k (1 + try Hashtbl.find no_order k with Not_found -> 0) end;
    if List.exists (fun l -> List.length l > 1) l then begin
      let at =
        if own <> [] then List.map (fun (f, a, b, _, _) -> f, a, b) own
        else List.sort_uniq compare (List.map (fun (f, _, _, _, _) -> f, 0, max_int) (List.concat_map (List.concat_map anywhere) l))
      in
      List.iter (fun at -> List.iter (go at) l) at
    end
  in
  (* Recursive values at the toplevel are in no expression. *)
  let item sub (i : Typedtree.structure_item) =
    (match i.str_desc with
    | Tstr_value (Recursive, l) ->
        let l = List.map (fun (b : Typedtree.value_binding) -> b.vb_expr) (Compiler.order l) in
        List.iter (fun at -> go at l) (List.sort_uniq compare (List.map (fun (f, _, _, _, _) -> f, 0, max_int) (List.concat_map anywhere l)))
    | _ -> ());
    Tast_iterator.default_iterator.structure_item sub i
  in
  let it = { (iter_typed one) with structure_item = item } in
  List.iter (fun t -> it.structure it t) !trees

(* ---------------------------------------------------------------- where results go *)

let filled = ref 0

(** A result that is put into a block that is there already: the block has to be one that [StandIn] made in the same function, for this
    value and for nothing else, and each of them gets one value, after it was made. So no value can get into a block that others have
    too, like the one that all empty arrays share. That the sizes and the tags are OCaml's own is what [compare_code] says; when the
    program runs, `vm.update` looks at them once more. *)
let targets fs =
  let name = target in
  let all f body = ignore (map (fun e -> f e; e) body) in
  List.iter
    (fun (f : fn) ->
      let blocks = Hashtbl.create 5 and named = Hashtbl.create 5 and got = Hashtbl.create 5 in
      let block at (x : exp) = match x.d with StandIn _ -> Hashtbl.replace named x.n (); Hashtbl.add blocks (name at) x.n | _ -> () in
      all (fun e -> match e.d with Let (v, x, _) -> block (mk V (Var v)) x | SetGlob (g, x) -> block (mk V (Glob g)) x | Seq (({ d = StandIn _; _ } as x), _) -> Hashtbl.replace named x.n () | _ -> ()) f.body;
      let time n = match Hashtbl.find_all times n with [ (_, from, until, _, _) ] -> from, until | _ -> complain "%s: a block for a recursive value is made twice" f.fname; 0, 0 in
      all
        (fun e ->
          match e.d with
          | StandIn _ when not (Hashtbl.mem named e.n) -> complain "%s: a block for a recursive value has no name" (place e.loc)
          | Op ({ name = "update"; _ }, [ at; x ]) -> (
              Hashtbl.add got (name at) ();
              match Hashtbl.find_all blocks (name at) with
              | [ n ] -> if snd (time n) >= fst (time e.n) then complain "%s: a value is put into %s before there is a block for it" (place x.loc) (name at)
              | l -> complain "%s: a value is put into %s, for which there are %d blocks in %s" (place x.loc) (name at) (List.length l) f.fname)
          | _ -> ())
        f.body;
      Hashtbl.iter (fun n _ -> incr filled; let k = List.length (Hashtbl.find_all got n) in
        (* Without a value only if something said that one never gets there. *)
        let gone () = match Hashtbl.find_all fillings n with [ x ] -> Hashtbl.mem excused (key x) | _ -> false in
        if not (k = 1 || (k = 0 && gone ())) then complain "%s in %s stands for a recursive value and gets %d values" n f.fname k) blocks)
    fs

(* ---------------------------------------------------------------- the text *)

let with_key k s = if s = "" then s else "\001" ^ k ^ "\002" ^ s
let tag e s = match e.d with Named (_, x) when x.n = e.n -> with_key (key e) s | _ -> if kind e <> None then with_key (key e) s else s

let strip f s =
  if not (String.contains s '\001') then s
  else begin
    let b = Buffer.create (String.length s) in
    let n = String.length s in
    let rec go i =
      if i < n then
        if s.[i] = '\001' then begin
          let j = String.index_from s i '\002' in
          f (String.sub s (i + 1) (j - i - 1));
          go (j + 1)
        end
        else (Buffer.add_char b s.[i]; go (i + 1))
    in
    go 0;
    Buffer.contents b
  end

(** The text without the numbers, to see how long it is. *)
let plain s = strip ignore s

(** Another text for the same. *)
let instead s text =
  let keys = Buffer.create 10 in
  ignore (strip (fun k -> Buffer.add_string keys (with_key k "x")) s);
  String.concat "" (String.split_on_char 'x' (Buffer.contents keys)) ^ text

let written : (string, unit) Hashtbl.t = Hashtbl.create 100000

(** The text as it is written into the file. *)
let arrive s = strip (fun k -> Hashtbl.replace written k ()) s

(* ---------------------------------------------------------------- measuring *)

(** With this file name the program notes which operations ran, see [cover_file]; the file says what the numbers mean. *)
let cover = ref ""
let places : (string, int) Hashtbl.t = Hashtbl.create 1000

(** How many of these statements a function has already where it is not nested: Blood counts each as a level. *)
let level : (int, int) Hashtbl.t = Hashtbl.create 1000

(** The operations in a line, as statements to put before it. In very long functions the later lines have none. *)
let covers (f : fn) ~nested s =
  let n = try Hashtbl.find level f.fid with Not_found -> 0 in
  if (not nested) && String.contains s '\001' then Hashtbl.replace level f.fid (n + 1);
  if n > 30 && not nested then []
  else begin
    let l = ref [] in
    ignore (strip (fun k -> if not (Hashtbl.mem makes k) then begin if not (Hashtbl.mem places k) then Hashtbl.replace places k (Hashtbl.length places); l := Printf.sprintf "vm.cover(%d)" (Hashtbl.find places k) :: !l end) s);
    List.sort_uniq compare !l
  end

(** Blood code for it. [first] is a word of the heap that is free. At its end the program adds the numbers of what ran to the
    file that STLA_COVER names. *)
let cover_file first =
  Out_channel.with_open_bin !cover (fun oc ->
      List.iter
        (fun (i, k) -> match Hashtbl.find_opt all k with Some (what, loc, f) -> Printf.fprintf oc "%d\t%s\t%s\t%s\n" i (place loc) f.fname what | None -> ())
        (List.sort compare (Hashtbl.fold (fun k i l -> (i, k) :: l) places [])));
  let n = Hashtbl.length places in
  let words = (n / 60) + 1 in
  words, Printf.sprintf {b|// Notes which operations run. Written by the translator for a measurement.
@overflow(wrap) pub fn VM.cover(vm: VM, i: u64) { let p = GLOBALS_START + %d + i / 60; let b: u64 = 2u64 << (i %% 60); vm.st(p, vm.ld(p) | b) }
@overflow(wrap) pub fn VM.write_cover(vm: VM) needs { Os } {
    let b: Vec<u8> = Vec.new()
    let i: u64 = 0
    while i < %d { if vm.ld(GLOBALS_START + %d + i / 60) & (2u64 << (i %% 60)) != 0 { let t: [u8] = "$i\n"; for c in t { b.push(c) } }; i += 1 }
    for e in vm.env {
        if e.len() > 11 && e.view_of()[0..11] == b"STLA_COVER=" {
            let path: Vec<u8> = Vec.new()
            for c in e.view_of()[11..e.len()] { path.push(c) }
            path.push(0)
            let _ = try { let f = Os.open(path, 0x441, 420)?; Os.write(f, b)? } catch { std.os.Errno { .. } => 0 }
        }
    }
}
|b} first n first

(** What did not arrive, and in how many cases there was a reason. *)
let finish ~verbose =
  (* Every number that was given to something has to be among those that were looked at, or a whole part was forgotten. *)
  let looked = Hashtbl.fold (fun _ n s -> n + s) kinds 0 in
  if looked <> !numbers then complain "%d expressions and patterns have a number, but %d were looked at" !numbers looked;
  let arrived = ref 0 and unused = ref 0 in
  Hashtbl.iter
    (fun k (what, loc, (f : fn)) ->
      if Hashtbl.mem written k then incr arrived
      else if not f.live then incr unused
      else
        match Hashtbl.find_opt excused k with
        | Some why -> Hashtbl.replace excuses why (1 + try Hashtbl.find excuses why with Not_found -> 0)
        | None -> complain "%s: %s in %s did not arrive" (place loc) what f.fname)
    all;
  if verbose then begin
    Printf.eprintf "  %d matches, functions with cases, handlers and patterns of let and parameters were tried out with %d values\n" !Probe.matches !Probe.trials;
    prerr_endline ("  the expressions of the typed tree: " ^ String.concat ", " (List.sort compare (Hashtbl.fold (fun what n l -> Printf.sprintf "%s: %d" what n :: l) reasons [])));
    prerr_endline ("  the typed tree has, and all were looked at: " ^ String.concat ", " (List.sort compare (Hashtbl.fold (fun what n l -> Printf.sprintf "%s: %d" what n :: l) kinds [])));
    Printf.eprintf "  %d pairs of parts whose order matters are in OCaml's order, and so are %d pairs of operands that were written; not looked at: %s\n" !pairs !written_pairs
      (String.concat ", " (List.sort compare (Hashtbl.fold (fun k n l -> Printf.sprintf "%s: %d" k n :: l) no_order [])));
    Printf.eprintf "%d expressions and patterns; of %d nodes of the inner tree %d arrived, %d are in functions that nobody uses" !numbers (Hashtbl.length all) !arrived !unused;
    Hashtbl.iter (fun why n -> Printf.eprintf ", %d %s" n why) excuses;
    prerr_newline ();
    List.iter (fun (u, l) -> Printf.eprintf "    in %s: %s\n" u (String.concat ", " l)) (List.sort compare !by_unit);
    Printf.eprintf "  %d values are put into a block that stands for them, each into one of its own\n" !filled;
    Printf.eprintf "  OCaml's own code has %d blocks that stand for recursive values and %d texts and places, counted by unit: all are here%s, and %d tests of a let for which OCaml has none\n" !stand_ins !texts
      (if !without_cases = 0 then "" else Printf.sprintf " (in %d units without what is in cases that are never reached)" !without_cases)
      (Hashtbl.length tested);
    prerr_endline ("  the same in what is left out: " ^ String.concat ", " (List.sort compare (Hashtbl.fold (fun what n l -> Printf.sprintf "%s: %d" what n :: l) left_counts [])));
    prerr_endline ("  found again at their places: " ^ String.concat ", " (List.sort compare (Hashtbl.fold (fun what n l -> Printf.sprintf "%s: %d" what n :: l) counts [])))
  end;
  match List.sort compare !complaints with
  | [] -> ()
  | l ->
      List.iteri (fun i s -> if verbose || i < 60 then prerr_endline s) l;
      failwith (Printf.sprintf "%d expressions of the source were lost" (List.length l))
