// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

import kotlin.math.*

data class Tile(val z:Int,val x:Int,val y:Int)
object TilePlan {
 fun region(south:Double,west:Double,north:Double,east:Double,minZoom:Int,maxZoom:Int,limit:Int):List<Tile> {
  require(east>=west)
  return tiles(bands(south,west,north,east,minZoom,maxZoom),limit)
 }
 fun bands(south:Double,west:Double,north:Double,east:Double,minZoom:Int,maxZoom:Int):List<TileBand> {
  require(listOf(south,west,north,east).all {it.isFinite()} && south in -85.05113..85.05113 && north in south..85.05113 && west in -180.0..180.0 && east in -180.0..180.0)
  require(minZoom in 0..18 && maxZoom in minZoom..18)
  val result=mutableListOf<TileBand>()
  for(z in minZoom..maxZoom) {
   val n=1 shl z
   fun x(lon:Double)=floor((lon+180)/360*n).toInt().coerceIn(0,n-1)
   fun y(lat:Double)=floor((1-asinh(tan(lat*PI/180))/PI)/2*n).toInt().coerceIn(0,n-1)
   val xa=x(west);val xb=x(east);val ya=y(north);val yb=y(south)
   if(west<=east) result.add(TileBand(z,xa..xb,ya..yb))
   else if(xa<=xb+1) result.add(TileBand(z,0 until n,ya..yb))
   else {result.add(TileBand(z,xa until n,ya..yb));result.add(TileBand(z,0..xb,ya..yb))}
  }
  return result
 }
 fun tiles(bands:List<TileBand>,limit:Int):List<Tile> {
  require(bands.sumOf {it.count}<=limit) {"Area exceeds $limit tiles; reduce its size or zoom range"}
  return buildList {for(b in bands) for(x in b.x) for(y in b.y) add(Tile(b.z,x,y))}
 }
}
data class TileBand(val z:Int,val x:IntRange,val y:IntRange){
 val count=(x.last-x.first+1L)*(y.last-y.first+1L)
}
private const val earthRadiusMiles=3958.7613
private fun radians(degrees:Double)=degrees*(PI/180)
private fun degrees(radians:Double)=radians*(180/PI)
private fun normalizedLongitude(degrees:Double)=((degrees+180)%360+360)%360-180
private fun rowLatitude(y:Int,n:Int)=atan(sinh(PI*(1-2.0*y/n)))

/** Widest longitude extent of the spherical cap inside each Mercator tile row. */
fun radiusTiles(lat:Double,lon:Double,miles:Double,low:Int,high:Int):List<TileBand>{
    val phi=radians(lat)
    val arc=miles/earthRadiusMiles
    val north=(lat+degrees(arc)).coerceAtMost(85.05113)
    val south=(lat-degrees(arc)).coerceAtLeast(-85.05113)
    val widest=asin((sin(phi)/cos(arc)).coerceIn(-1.0,1.0))
    val rows=TilePlan.bands(south,0.0,north,0.0,low,high)
    return buildList {
        for(b in rows){
            val n=1 shl b.z
            for(y in b.y){
                val rowSouth=rowLatitude(y+1,n)
                val rowNorth=rowLatitude(y,n)
                val latitude=widest.coerceIn(rowSouth,rowNorth)
                val extent=acos(((cos(arc)-sin(phi)*sin(latitude))/(cos(phi)*cos(latitude))).coerceIn(-1.0,1.0))
                val degrees=degrees(extent)
                val west=if(extent==PI) -180.0 else normalizedLongitude(lon-degrees)
                val east=if(extent==PI) 180.0 else normalizedLongitude(lon+degrees)
                val middle=degrees((rowSouth+rowNorth)/2)
                addAll(TilePlan.bands(middle,west,middle,east,b.z,b.z))
            }
        }
    }
}

fun framedTiles(lat:Double,lon:Double,zoom:Double,width:Double,height:Double,low:Int,high:Int):List<TileBand>{
    val world=512*2.0.pow(zoom)
    val y=asinh(tan(radians(lat.coerceIn(-85.05113,85.05113))))
    fun latitude(delta:Double)=degrees(atan(sinh(y+delta*PI/world))).coerceIn(-85.05113,85.05113)
    fun longitude(value:Double)=((value+180)%360+360)%360-180
    val span=width*180/world
    val west=if(width>=world) -180.0 else longitude(lon-span)
    val east=if(width>=world) 180.0 else longitude(lon+span)
    return TilePlan.bands(latitude(-height),west,latitude(height),east,low,high)
}

/** Walk clockwise square rings in XYZ coordinates, clipping each edge to the download area. */
fun spiralTiles(bands:List<TileBand>,latitude:Double,longitude:Double):Sequence<Tile> = sequence {
    for((zoom,level) in bands.groupBy { it.z }.entries.sortedBy { it.key }){
        val n=1 shl zoom
        val lat=latitude.coerceIn(-85.05113,85.05113)
        val center=TilePlan.bands(lat,longitude,lat,longitude,zoom,zoom).single()
        val cx=center.x.first
        val cy=center.y.first
        // Keep exactly one copy of each column, using the closest wrapped world.
        val west=cx-n/2
        val east=west+n-1
        val rows=mutableMapOf<Int,MutableList<IntRange>>()
        var minX=Int.MAX_VALUE
        var maxX=Int.MIN_VALUE
        for(band in level) for(shift in listOf(-n,0,n)){
            val x=max(west,band.x.first+shift)..min(east,band.x.last+shift)
            if(x.isEmpty()) continue
            minX=min(minX,x.first);maxX=max(maxX,x.last)
            for(y in band.y) rows.getOrPut(y){mutableListOf()}.add(x)
        }
        val minY=rows.keys.min()
        val maxY=rows.keys.max()
        rows.values.forEach {it.sortBy(IntRange::first)}
        fun tile(x:Int,y:Int)=Tile(zoom,((x % n) + n) % n,y)
        suspend fun SequenceScope<Tile>.vertical(x:Int,start:Int,end:Int,down:Boolean){
            if(x !in minX..maxX) return
            val range=max(start,minY)..min(end,maxY)
            for(y in if(down) range else range.reversed()){
                if(rows[y]?.any {x in it}==true) yield(tile(x,y))
            }
        }
        suspend fun SequenceScope<Tile>.horizontal(y:Int,start:Int,end:Int,right:Boolean){
            val spans=rows[y] ?: return
            for(span in if(right) spans else spans.asReversed()){
                val range=max(start,span.first)..min(end,span.last)
                for(x in if(right) range else range.reversed()) yield(tile(x,y))
            }
        }
        if(rows[cy]?.any {cx in it}==true) yield(tile(cx,cy))
        val lastRing=maxOf(cx-minX,maxX-cx,cy-minY,maxY-cy)
        for(r in 1..lastRing){
            vertical(cx+r,cy-r+1,cy+r,true)
            horizontal(cy+r,cx-r,cx+r-1,false)
            vertical(cx-r,cy-r,cy+r-1,false)
            horizontal(cy-r,cx-r+1,cx+r,true)
        }
    }
}

