-- Load as a debug scenario in an isolated test profile. It moves and injures the test player.
Events.OnGameBoot.Add(function()
    debugScenarios.WildProbe = {
        name="Wild probe",forceLaunch=true,startLoc={x=10835,y=10144,z=0},
        setSandbox=function()
            SandboxVars.Zombies=6
            SandboxVars.ZombieLore.Toughness=2
        end,
        onStart=function()
            local ticks,npc,x,y,zed=0
            local chosenWeapon
            local travel=0
            local player=getPlayer()
            local baseHealth,hitAt,deadAt
            local raised,loweredAt=false,nil
            local function check()
                ticks=ticks+1
                if ticks==2 then
                    for i=1,150 do CJSWildEncounters.check(player) end
                elseif ticks==5 then
                    local objects=getCell():getObjectListForLua()
                    local count=0
                    for i=0,objects:size()-1 do
                        local actor=objects:get(i)
                        if actor:getObjectName()=="WildSurvivor" then
                            npc=actor
                            count=count+1
                        end
                    end
                    assert(count==2,"population cap or spawn failed")
                    player:setInvisible(false)
                    x=npc:getX()
                    y=npc:getY()
                    chosenWeapon=npc:getPrimaryHandItem()
                    local supported={Hammer=true,Wrench=true,RollingPin=true,Nightstick=true}
                    assert(supported[chosenWeapon:getType()],"unsupported weapon")
                    assert(npc:getWornItems():size()>0,"empty outfit")
                    assert(npc:getVariableString("Weapon")=="1handed","incorrect weapon pose")
                    print("WILDPROBE spawned",x,y)
                elseif npc then
                    travel=math.max(travel,math.abs(npc:getX()-x)+math.abs(npc:getY()-y))
                    if not zed and ticks>=120 and travel>0.2 then
                        assert(npc:hasActiveModel(),"missing human model")
                        if MeleeGameProbe then
                            zed=MeleeGameProbe.spawnNormal(npc)
                            assert(MeleeGameProbe.verify(npc,zed,player),"melee probe failed")
                            print("WILDPROBE equip, miss, cover, mixed health PASS")
                        else
                            zed=addZombiesInOutfit(npc:getX(),npc:getY(),0,1,"Farmer",50):get(0)
                        end
                        zed:setHealth(0.6)
                        print("WILDPROBE walking and visible",travel)
                    elseif zed and (baseHealth or zed:isDead()) and not hitAt then
                        local away=loweredAt and ticks-loweredAt<=75
                        player:setX(npc:getX()+(away and 15 or 0.25))
                        player:setY(npc:getY())
                        player:setLastX(player:getX())
                        player:setLastY(player:getY())
                        player:setNextX(player:getX())
                        player:setNextY(player:getY())
                        player:setCurrentSquareFromPosition()
                        if not baseHealth then
                            player:setGodMod(false)
                            baseHealth=player:getBodyDamage():getOverallBodyHealth()
                        end
                        local aiming=npc:getAnimationStateName()=="aim"
                        if aiming then
                            assert(not loweredAt,"recognized player triggered aim again")
                            raised=true
                        elseif raised and not loweredAt then
                            loweredAt=ticks
                        end
                        assert(player:getBodyDamage():getOverallBodyHealth()>=baseHealth,"unprovoked attack")
                        if loweredAt and ticks-loweredAt>=180 then
                            print("WILDPROBE raised, recognized and stayed neutral after killing zombie")
                            local weapon=player:getInventory():AddItem("Base.Hammer")
                            npc:Hit(weapon,player,0.01,false,1,false)
                            assert(not npc:isDead(),"test blow killed survivor")
                            hitAt=ticks
                        end
                    elseif hitAt and not deadAt then
                        if player:getBodyDamage():getOverallBodyHealth()<baseHealth then
                            assert(npc:getPrimaryHandItem()==chosenWeapon,"weapon rerolled")
                            print("WILDPROBE retaliated")
                            npc:setHealth(0)
                            deadAt=ticks
                        end
                    elseif deadAt and ticks>deadAt+10 then
                        assert(not getCell():getObjectListForLua():contains(npc))
                        print("WILDPROBE PASS")
                        Events.OnTick.Remove(check)
                    end
                end
                assert(ticks<2200,"encounter test timed out")
            end
            Events.OnTick.Add(check)
        end
    }
    getDebugOptions():setBoolean("DebugScenario.ForceLaunch",true)
end)
