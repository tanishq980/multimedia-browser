package com.multimediabrowser;

import java.util.Arrays;

/** Speaker-dependent, short isolated phrase detector. No stored PCM. */
public final class WakeShape {
    public static final int N=320, K=16;
    private final double[] win=new double[N], coef=new double[K*3], frame=new double[N];
    private final float[][] history=new float[110][K];
    private int head, voiced, quiet, warm, above;
    private double floor=90;
    public WakeShape(){
        for(int i=0;i<N;i++)win[i]=.5-.5*Math.cos(2*Math.PI*i/(N-1));
        for(int i=0;i<coef.length;i++)coef[i]=2*Math.cos(2*Math.PI*210*Math.pow(23.0,(double)i/(coef.length-1))/16000);
    }
    private void features(short[] x,float[] out){
        for(int i=1;i<N;i++)frame[i]=(x[i]-.95*x[i-1])*win[i];
        double mean=0,norm=0;
        for(int k=0;k<K;k++){
            double power=1;
            for(int b=3*k;b<3*k+3;b++){
                double a=0,c=0,q=coef[b];
                for(int i=0;i<N;i++){double z=frame[i]+q*a-c;c=a;a=z;}
                power+=Math.max(0,a*a+c*c-q*a*c);
            }
            out[k]=(float)Math.log(power); mean+=out[k]/K;
        }
        for(int k=0;k<K;k++){out[k]-=mean;norm+=out[k]*out[k];}
        norm=Math.sqrt(norm+1e-6);
        for(int k=0;k<K;k++)out[k]/=norm;
    }
    /** Trim PhraseGate pre-roll and trailing quiet. */
    public float[][] shortcut(byte[] pcm){
        int n=pcm.length/(2*N)-52;
        if(n<23||n>165)return new float[0][];
        float[][] result=new float[n][K];
        short[] x=new short[N];
        for(int i=0;i<n;i++){
            int p=(i+9)*2*N;
            for(int k=0;k<N;k++,p+=2)x[k]=(short)((pcm[p]&255)|(pcm[p+1]<<8));
            features(x,result[i]);
        }
        return result;
    }
    public static double score(float[][] a,float[][] b){
        if(a.length<23 || b.length<23)return 2;
        double diff=Math.abs(a.length-b.length)/(double)Math.max(a.length,b.length);
        if(diff>.30)return 2;
        int m=b.length,n=a.length;
        double[][] cost=new double[n+1][m+1];
        for(double[] row:cost)Arrays.fill(row,1e6);
        cost[0][0]=0;
        for(int i=1;i<=n;i++){
            for(int j=Math.max(1,i*m/n-11);j<=Math.min(m,i*m/n+11);j++){
                double value=0;
                for(int k=0;k<K;k++){
                    double delta=a[i-1][k]-b[j-1][k];
                    value+=delta*delta;
                }
                cost[i][j]=(.3+.45*i/n)*value+Math.min(cost[i-1][j-1],.09+Math.min(cost[i][j-1],cost[i-1][j]));
            }
        }
        return cost[n][m]/Math.max(n,m)+.12*diff;

    }
    public static int choose(float[][] sample,java.util.List<float[][]> refs){
        double first=2,second=2;
        int hit=-1;
        for(int i=0;i+1<refs.size();i+=2){
            double s=(score(sample,refs.get(i))+score(sample,refs.get(i+1)))*.5;
            if(s<first){second=first;first=s;hit=i/2;}
            else if(s<second)second=s;
        }
        return first<.185 && second-first>.026?hit:-1;
    }
    public float[][] accept(short[] pcm){
        double power=0;
        for(short x:pcm)power+=(double)x*x;
        double rms=Math.sqrt(power/N);
        if(warm++<20){floor=.8*floor+.2*rms;return null;}
        features(pcm,history[head]);head=(head+1)%history.length;
        boolean loud=rms>Math.max(120,floor*2.4);
        if(voiced==0){
            above=loud?above+1:0;
            if(!loud)floor+=.05*(rms-floor);
            if(above>=2){voiced=4;quiet=0;above=0;}
            return null;
        }
        voiced++;
        quiet=loud?0:quiet+1;
        if(voiced>105){voiced=0;floor=Math.max(floor,rms*.6);return null;}
        if(quiet<14)return null;
        int n=voiced-quiet+2;voiced=0;
        if(n<17 || n>90)return null;
        float[][] result=new float[n][];
        for(int i=0;i<n;i++)result[i]=history[(head+history.length-quiet+2-n+i)%history.length].clone();
        return result;
    }
    public static double distance(float[][] x,float[][] y){
        int n=x.length,m=y.length;
        if(n<1 || m<1 || n>m*1.35 || m>n*1.35)return 2;
        double[] prev=new double[m+1],row=new double[m+1];
        Arrays.fill(prev,1e6);prev[0]=0;
        for(int i=1;i<=n;i++){
            Arrays.fill(row,1e6);
            int center=(i*m)/n;
            for(int k=Math.max(1,center-10);k<=Math.min(m,center+10);k++){
                double dot=0;
                for(int b=0;b<K;b++)dot+=x[i-1][b]*y[k-1][b];
                row[k]=Math.max(0,1-dot)+Math.min(prev[k-1],.06+Math.min(prev[k],row[k-1]));
            }
            double[] tmp=prev;prev=row;row=tmp;
        }
        return prev[m]/Math.max(n,m);
    }
    public static boolean match(float[][] test,float[][] a,float[][] b,float[][] c){
        int count=0;
        for(float[][] ref:new float[][][]{a,b,c}) if(distance(test,ref)+.65*Math.abs(test.length-ref.length)/Math.max(1,Math.max(test.length,ref.length))<.13)count++;
        return count>=2;
    }
}
