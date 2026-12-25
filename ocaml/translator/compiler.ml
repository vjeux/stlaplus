(* What OCaml's own compiler makes of the same typed trees. Where OCaml's code depends on rules that nobody can see in the source, this
   asks the compiler instead of having them once more: for recursive values, and for the names of functions. The translation is also
   compared with its code, see [Check.compare_code]. *)

open Lambda

(** The environments in the trees are only outlines. *)
let whole = { Tast_mapper.default with env = (fun _ e -> Load.env e) }

(* ---------------------------------------------------------------- recursive values *)

type answer =
  | Now  (** computed before the others, which can refer to it; it refers to none of them *)
  | Plain  (** a function: there is nothing to compute *)
  | Later of int  (** a block of so many fields is there first, and gets the value then *)
  | Later_function  (** a function behind something that has to be computed *)

let id_of (b : Typedtree.value_binding) = match b.vb_pat.pat_desc with Tpat_var (id, _, _) -> id | _ -> failwith "a pattern in a let rec"
let is_stand_in name = String.starts_with ~prefix:"caml_alloc_dummy" name

(** What [compile_letrec] of value_rec_compiler.ml does with these definitions. *)
let ask (l : Typedtree.value_binding list) : answer list =
  let defs = List.map (fun (b : Typedtree.value_binding) -> id_of b, b.vb_rec_kind, Translcore.transl_exp ~scopes:Debuginfo.Scoped_location.empty_scopes (whole.expr whole b.vb_expr)) l in
  let blocks = ref [] and now = ref [] and functions = ref [] and filled = ref [] in
  let rec read = function
    | Llet (_, _, id, Lprim (Pccall { prim_name; _ }, args, _), rest) when is_stand_in prim_name ->
        blocks := (id, match args with [ Lconst (Const_int n) ] when prim_name <> "caml_alloc_dummy_lazy" -> n | _ -> 1) :: !blocks;
        read rest
    | Llet (_, _, id, _, rest) -> now := id :: !now; read rest
    | Lletrec (l, rest) -> functions := List.map (fun b -> b.id) l; read rest
    | Lsequence (Lprim (Pccall _, [ Lvar id; _ ], _), rest) -> filled := id :: !filled; read rest
    | Lconst _ -> ()
    | _ -> failwith "code for recursive values that this does not know"
  in
  read (Value_rec_compiler.compile_letrec defs lambda_unit);
  if List.rev !filled <> List.rev_map fst !blocks then failwith "blocks for recursive values are filled in another order";
  let l =
    List.map
      (fun (id, _, def) ->
        match List.assoc_opt id !blocks with
        | Some n -> id, Later n
        | None when List.mem id !now -> id, Now
        | None when List.mem id !functions -> id, ( match def with Lfunction _ -> Plain | _ -> Later_function)
        | None -> failwith "a recursive value is nowhere")
      defs
  in
  (* Both groups keep the order of the source. *)
  let own = List.filter_map (fun (id, a) -> if a = Now then Some id else None) l in
  if List.rev !now <> own then failwith "recursive values are computed in another order";
  List.map snd l

(** Those with something to compute, in the order in which they are computed. *)
let order l =
  let l = List.combine l (ask l) in
  let some f = List.filter_map (fun (b, a) -> if f a then Some b else None) l in
  some (fun a -> a = Now) @ some (function Later _ | Later_function -> true | _ -> false)

(* ---------------------------------------------------------------- whole units *)

(** What stands for [__FUNCTION__] here. The code for that is a text without a place, but a call of a C function says where it stands,
    and in which function that is. *)
let asks_name = "name of this function"

let expr (sub : Tast_mapper.mapper) (e : Typedtree.expression) =
  match e.exp_desc with
  | Texp_ident (p, l, ({ val_kind = Val_prim { prim_name = "%loc_FUNCTION"; _ }; _ } as d)) ->
      let e = { e with exp_env = Load.env e.exp_env } in
      let f = { e with exp_desc = Texp_ident (p, l, { d with val_kind = Val_prim (Primitive.simple ~name:asks_name ~arity:1 ~alloc:true) }) } in
      { e with exp_desc = Texp_apply (f, [ Nolabel, Arg { e with exp_desc = Texp_constant (Const_int 0) } ]) }
  | _ -> Tast_mapper.default.expr sub e

let codes : (string, lambda) Hashtbl.t = Hashtbl.create 100

(** The names of units whose calls are not translated, see `leave_out` in main.ml. *)
let without : (string, unit) Hashtbl.t = Hashtbl.create 5

let structure_items (sub : Tast_mapper.mapper) (s : Typedtree.structure) =
  let rec head = function Path.Pident id -> Ident.name id | Path.Pdot (p, _) | Path.Papply (p, _) | Path.Pextra_ty (p, _) -> head p in
  let rec calls (e : Typedtree.expression) = match e.exp_desc with Texp_apply (f, _) -> calls f | Texp_ident (p, _, _) -> Hashtbl.mem without (head p) | _ -> false in
  let stays (i : Typedtree.structure_item) =
    match i.str_desc with Tstr_eval (e, _) -> not (calls e) | Tstr_value (_, l) -> not (List.for_all (fun (b : Typedtree.value_binding) -> calls b.vb_expr) l) | _ -> true in
  Tast_mapper.default.structure sub { s with str_items = List.filter stays s.str_items }

(** The code of a unit, before the compiler makes it better. *)
let code name (t : Typedtree.structure) =
  match Hashtbl.find_opt codes name with
  | Some c -> c
  | None ->
      let old = !Location.warning_reporter in
      Location.warning_reporter := (fun _ _ -> None);
      Load.at name;
      let it = { whole with expr; structure = structure_items } in
      let c = try (Translmod.transl_store_implementation name (it.structure it t, Tcoerce_none)).code with Misc.Fatal_error -> failwith (name ^ ": OCaml's compiler cannot make code of it") in
      Load.at "Nothing";
      Location.warning_reporter := old;
      Hashtbl.replace codes name c;
      c

let rec iter f c = f c; iter_head_constructor (iter f) c

(** The name that OCaml gives the function around this place. *)
let function_name name t (loc : Location.t) =
  let found = ref [] in
  iter
    (function
      | Lprim (Pccall { prim_name; _ }, _, (Loc_known { loc = l; _ } as at)) when prim_name = asks_name && l.loc_start = loc.loc_start && l.loc_end = loc.loc_end ->
          found := Debuginfo.Scoped_location.string_of_scoped_location at :: !found
      | _ -> ())
    (code name t);
  match List.sort_uniq compare !found with [ s ] -> s | _ -> failwith (Printf.sprintf "%s: the name of the function at %d" name loc.loc_start.pos_lnum)

(** The blocks that stand for recursive values in a unit, by kind, and all texts in it. *)
let stand_ins c =
  let l = ref [] in
  iter
    (function
      | Llet (_, _, id, Lprim (Pccall { prim_name; _ }, args, _), _) when is_stand_in prim_name ->
          let n = match args with [ Lconst (Const_int n) ] -> n | _ -> failwith "size of a stand-in" in
          l := (if Ident.name id = "letrec_function_context" then "a function" else if prim_name = "caml_alloc_dummy_lazy" then "a lazy value" else Printf.sprintf "%d %s" n (if prim_name = "caml_alloc_dummy_float" then "numbers" else "fields")) :: !l
      | _ -> ())
    c;
  List.sort compare !l

let texts c =
  let l = Hashtbl.create 100 in
  let rec constant = function Const_immstring s -> Hashtbl.replace l s () | Const_block (_, k) -> List.iter constant k | _ -> () in
  iter (function Lconst k -> constant k | Lstringswitch (_, k, _, _) -> List.iter (fun (s, _) -> Hashtbl.replace l s ()) k | _ -> ()) c;
  l
