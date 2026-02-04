package rs.ac.bg.etf.pp1;


import rs.etf.pp1.symboltable.concepts.*;
public class Node {
	Obj obj = null;
	Obj arrayLenObj = null; // length
	Struct struct = null;
	Struct enumTypeSt = null;
	boolean isExprSingleEnum = false;
	
	public Node() {
		// TODO Auto-generated constructor stub
	}
	
	public Node(Node n) {
		this.obj = n.obj;
		this.struct = n.struct;
		this.enumTypeSt = n.enumTypeSt;
		this.isExprSingleEnum = n.isExprSingleEnum;
		this.arrayLenObj = n.arrayLenObj;
	}
}
