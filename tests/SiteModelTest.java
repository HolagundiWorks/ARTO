package local.dashboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import local.dashboard.BuildingWindFlow.Box;

/** Every shape, turned every way, with all kinds of neighbours. */
public final class SiteModelTest {
    private static void yes(String what,boolean so) { if(!so) throw new AssertionError(what); }
    public static void main(String[] none) {
        Random random=new Random(7); int flows=0,lines=0;
        for(int round=0;round<4000;round++) {
            SiteModel model=new SiteModel(); model.shape=random.nextInt(4); model.faces=random.nextInt(4); model.storeys=1+random.nextInt(10); model.width=6+random.nextInt(25); model.depth=6+random.nextInt(25);
            for(SiteModel.Side side:model.sides) { side.kind=random.nextInt(3); side.storeys=1+random.nextInt(10); side.height=3+random.nextInt(13); side.distance=2+random.nextInt(14); }
            String text=model.write(); yes("kept "+text,SiteModel.read(text).write().equals(text)); double s=model.scale(),e0=99,e1=-99,n0=99,n1=-99,area=0; List<Box> own=new ArrayList<>(),all=new ArrayList<>();
            for(Box one:model.own()) { yes("a real part "+text,one.e1>one.e0 && one.n1>one.n0 && one.top==model.storeys*3); e0=Math.min(e0,one.e0); e1=Math.max(e1,one.e1); n0=Math.min(n0,one.n0); n1=Math.max(n1,one.n1); area+=(one.e1-one.e0)*(one.n1-one.n0); own.add(SiteModel.scaled(one,s)); }
            yes("the size asked for "+text,Math.abs(e1-e0-model.width)<1e-9 && Math.abs(n1-n0-model.depth)<1e-9 && Math.abs(e1+e0)<1e-9 && Math.abs(n1+n0)<1e-9); yes("no more than the plot",area<=model.width*model.depth+1e-6 && (model.shape!=0 || Math.abs(area-model.width*model.depth)<1e-6));
            if(model.shape==SiteModel.L || model.shape==SiteModel.U) { double e=model.shape==SiteModel.U?new double[]{0,1,0,-1}[model.faces]:new double[]{1,1,-1,-1}[model.faces],n=model.shape==SiteModel.U?new double[]{1,0,-1,0}[model.faces]:new double[]{1,-1,-1,1}[model.faces]; for(Box one:model.own()) yes("open where it is said to be "+text,!one.contains(e*model.width*.49,n*model.depth*.49,1,0)); }
            all.addAll(own);
            for(int i=0;i<4;i++) { Box beside=model.beside(i); yes("beside "+i,(beside==null)==(model.sides[i].kind==0)); if(beside==null) continue; double gap=i==0?beside.n0-n1:i==1?beside.e0-e1:i==2?n0-beside.n1:e0-beside.e1; yes("its distance "+text,Math.abs(gap-model.sides[i].distance)<1e-9); yes("trees "+text,(model.sides[i].kind==2)==!model.trees(i).isEmpty()); all.add(SiteModel.scaled(beside,s)); }
            for(Box one:all) yes("on the ground that is drawn "+text,Math.hypot(Math.max(Math.abs(one.e0),Math.abs(one.e1)),Math.max(Math.abs(one.n0),Math.abs(one.n1)))<=4.51 && one.top<=4.11);
            List<Box> order=SiteModel.order(all); yes("none lost",order.size()==all.size()); for(int i=0;i<order.size();i++) for(int j=i+1;j<order.size();j++) { Box first=order.get(i),then=order.get(j); yes("nearer ones come later "+text,first.e0<then.e1-1e-6 || first.n0<then.n1-1e-6 || first.top<=then.bottom+1e-6); }
            if(round%25!=0) continue; int bearing=random.nextInt(72)*5; Box[] solids=all.toArray(new Box[0]); BuildingWindFlow flow=new BuildingWindFlow(solids,bearing); flows++; double top=own.get(0).top;
            for(double[] seed:new double[][]{{-3.1,.35},{3.1,.35},{-1.7,.35},{1.7,.35},{-.5,top+.1},{.6,top+.1}}) for(BuildingWindFlow.Sample at:flow.trace(seed[0],seed[1])) { for(Box box:solids) yes("wind outside of walls "+text,!box.contains(at.east,at.north,at.up,0)); lines++; }
            BuildingWindFlow.Wake wake=new BuildingWindFlow.Wake(own.toArray(new Box[0]),solids,bearing); for(double time=1;time<6;time+=.5) for(BuildingWindFlow.Wake.Vortex one:wake.vortices(time)) for(BuildingWindFlow.Sample at:one.points) if(at!=null) for(Box box:solids) yes("eddies outside of walls "+text,!box.contains(at.east,at.north,at.up,0));
        }
        for(String bad:new String[]{"","1,2","a,b,c,d,e,f,g,h,i,j,k,l,m,n,o,p,q,r,s,t,u"}) yes("not a model",SiteModel.read(bad)==null); yes("held within limits",SiteModel.read("9,99,1,99,7,5,0,99,99,0,2,6,6,0,2,6,6,0,2,6,6").write().equals("3,10,6,30,3,2,1,15,15,0,2,6,6,0,2,6,6,0,2,6,6"));
        System.out.println("SiteModelTest: 4000 models, "+flows+" winds, "+lines+" points of them, all outside of walls");
    }
}
